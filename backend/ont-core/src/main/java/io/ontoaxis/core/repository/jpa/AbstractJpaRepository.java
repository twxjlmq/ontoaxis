package io.ontoaxis.core.repository.jpa;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import jakarta.persistence.FlushModeType;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.Selection;
import jakarta.persistence.metamodel.Attribute;

import io.ontoaxis.core.dto.DataChangeMetadataDTO;
import io.ontoaxis.core.entity.BaseEntity;
import io.ontoaxis.core.SupportRecordCreator;
import io.ontoaxis.core.SupportRecordUpdater;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.BaseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;
import org.springframework.transaction.annotation.Transactional;

/**
 * 实现core的String主键CRUD，统一在实际写入后发布独立快照，不要求业务服务处理通知。
 * <p>
 * 普通查询复用JPA及一级缓存；仅变更历史采集使用独立数据库投影，避免把已修改对象当作旧值。
 * 完整单次/批量持久化用例使用REQUIRED事务，加入上层Service事务；内部步骤不检查事务状态。
 * </p>
 *
 * @param <T> 实体类型
 * @author 乌草坡
 * @since 0.1.0
 */
public abstract class AbstractJpaRepository<T extends BaseEntity> extends JpaOperations<T, Object>
		implements BaseRepository<T> {

	private static final Logger logger = LoggerFactory.getLogger(AbstractJpaRepository.class);

	private static final int BATCH_LIMIT = 500;

	private static final int READ_LIMIT = 1000;

	/**
	 * 公共技术依赖由JPA基类统一注入。
	 * @param unavailable 数据库缺失策略
	 */
	protected AbstractJpaRepository(Supplier<? extends RuntimeException> unavailable) {
		super(unavailable);
	}

	@Override
	public T find(String id) {
		return findById(id).orElse(null);
	}

	@Override
	public List<T> finds() {
		return findAll();
	}

	@Override
	@Transactional
	public <S extends T> S save(S entity) {
		return save(entity, null);
	}

	/**
	 * 按JPA新增或合并并携带显式可信来源；不从请求或Session猜测操作者。
	 * @param entity 待保存实体
	 * @param metadata 可信业务来源，可空表示普通技术变更
	 */
	@Transactional
	public <S extends T> S save(S entity, DataChangeMetadataDTO metadata) {
		Objects.requireNonNull(entity, "实体不能为空");
		T before = entity.getId() == null ? null : readBeforeState(entity.getId());
		if (before != null)
			return mergeAndNotify(entity, before, metadata);
		if (entity.getId() == null)
			entity.setId(UUID.randomUUID().toString());
		stamp(entity, null, metadata);
		S saved = entities().save(entity);
		entityManager().flush();
		copyVersion(saved, entity);
		afterSave(entity);
		emit(null, entity, "CREATE", metadata);
		return saved;
	}

	@Override
	@Transactional
	public void update(T entity) {
		update(entity, null);
	}

	/**
	 * 只更新已存在实体，交由JPA合并并校验Version；通知在写入和关联钩子完成之后。
	 * @param entity 更新后的独立实体
	 * @param metadata 可信业务来源
	 */
	@Transactional
	public void update(T entity, DataChangeMetadataDTO metadata) {
		Objects.requireNonNull(entity, "实体不能为空");
		mergeAndNotify(entity, readBeforeState(entity.getId()), metadata);
	}

	/**
	 * @param entity 要合并的实体
	 * @param before 本次统一读取的数据库旧状态
	 * @param metadata 可选可信来源
	 * @return JPA合并后的实例
	 */
	@SuppressWarnings("unchecked")
	private <S extends T> S mergeAndNotify(S entity, T before, DataChangeMetadataDTO metadata) {
		if (before == null)
			throw new BusinessException(404, "ENTITY_NOT_FOUND", "实体不存在");
		verifyVersion(entity, before);
		Object beforeSnapshot = capture(before);
		stamp(entity, before, metadata);
		T merged = entities().save(entity);
		entityManager().flush();
		advanceVersionIfUnchanged(merged, before);
		copyVersion(merged, entity);
		afterUpdate(entity);
		afterLoad(merged);
		emitSnapshot(beforeSnapshot, entity, "UPDATE", metadata);
		return (S) merged;
	}

	@Override
	@Transactional
	public void delete(String id) {
		delete(id, (DataChangeMetadataDTO) null);
	}

	/**
	 * 删除前读取独立旧值，不存在时幂等返回且不发布事件。
	 * @param id 稳定主键
	 * @param metadata 可信业务来源
	 */
	@Transactional
	public void delete(String id, DataChangeMetadataDTO metadata) {
		T before = readBeforeState(id);
		if (before == null)
			return;
		Object snapshot = capture(before);
		DataChangeMetadataDTO source = source(before, "DELETE", metadata);
		beforeDelete(before);
		entities().delete(before);
		entityManager().flush();
		afterDelete(before);
		notifyChange(snapshot, null, source);
	}

	@Override
	@Transactional
	public void delete(T entity) {
		Objects.requireNonNull(entity, "实体不能为空");
		delete(List.of(entity));
	}

	@Override
	@Transactional
	public void delete(String... ids) {
		Objects.requireNonNull(ids, "标识集合不能为空");
		checkBatch(ids.length);
		if (ids.length == 0)
			return;
		var identifiers = Arrays.stream(ids).map(this::identifier).distinct().toList();
		removeMany(readBeforeStates(identifiers));
	}

	@Override
	@Transactional
	public void delete(Collection<T> entities) {
		checkEntities(entities);
		if (entities.isEmpty())
			return;
		var identifiers = entities.stream().map(entity -> identifier(entity.getId())).distinct().toList();
		var current = readBeforeStates(identifiers);
		var byId = current.stream().collect(Collectors.toMap(BaseEntity::getId, Function.identity()));
		for (T entity : entities) {
			var before = byId.get(entity.getId());
			if (before != null)
				verifyVersion(entity, before);
		}
		removeMany(current);
	}

	/**
	 * @param items 已读取并校验版本的实际存在实体，统一删除后再通知。
	 */
	private void removeMany(List<T> items) {
		if (items.isEmpty())
			return;
		var snapshots = new ArrayList<Object>();
		var sources = new ArrayList<DataChangeMetadataDTO>();
		for (T entity : items) {
			snapshots.add(capture(entity));
			sources.add(source(entity, "DELETE", null));
		}
		beforeBatchDelete(items);
		var manager = entityManager();
		var builder = manager.getCriteriaBuilder();
		var criteria = builder.createQuery(this.entityClass);
		var root = criteria.from(this.entityClass);
		var type = manager.getMetamodel().entity(this.entityClass);
		var key = type.getId(type.getIdType().getJavaType());
		criteria.select(root)
			.where(root.get(key.getName()).in(items.stream().map(item -> identifier(item.getId())).toList()));
		manager.createQuery(criteria).setFlushMode(FlushModeType.COMMIT).getResultList();
		entities().deleteAll(items);
		manager.flush();
		afterBatchDelete(items);
		for (int index = 0; index < items.size(); index++)
			notifyChange(snapshots.get(index), null, sources.get(index));
	}

	@Override
	@Transactional
	public Collection<T> batchSave(Collection<T> entities) {
		return saveAll(entities);
	}

	@Override
	@Transactional
	public void batchUpdate(Collection<T> entities) {
		checkEntities(entities);
		if (entities.isEmpty())
			return;
		var items = List.copyOf(entities);
		var ids = items.stream().map(entity -> identifier(entity.getId())).toList();
		if (new HashSet<>(ids).size() != ids.size())
			throw new BusinessException(400, "DUPLICATE_ENTITY_ID", "批量实体包含重复标识");
		var previous = readBeforeStates(ids).stream().collect(Collectors.toMap(BaseEntity::getId, Function.identity()));
		var snapshots = new ArrayList<Object>();
		for (T entity : items) {
			var before = previous.get(entity.getId());
			if (before == null)
				throw new BusinessException(404, "ENTITY_NOT_FOUND", "实体不存在");
			verifyVersion(entity, before);
			snapshots.add(capture(before));
			stamp(entity, before, null);
		}
		var manager = entityManager();
		var builder = manager.getCriteriaBuilder();
		var criteria = builder.createQuery(this.entityClass);
		var root = criteria.from(this.entityClass);
		var type = manager.getMetamodel().entity(this.entityClass);
		var key = type.getId(type.getIdType().getJavaType());
		criteria.select(root).where(root.get(key.getName()).in(ids));
		manager.createQuery(criteria).setFlushMode(FlushModeType.COMMIT).getResultList();
		var merged = entities().saveAll(items);
		manager.flush();
		for (int index = 0; index < items.size(); index++)
			advanceVersionIfUnchanged(merged.get(index), previous.get(items.get(index).getId()));
		for (int index = 0; index < items.size(); index++)
			copyVersion(merged.get(index), items.get(index));
		afterBatchUpdate(items);
		for (int index = 0; index < items.size(); index++)
			emitSnapshot(snapshots.get(index), items.get(index), "UPDATE", null);
	}

	/**
	 * 仅供写入采集旧状态，避免托管对象已修改或自动flush覆盖变更前数据。
	 * @param id 实体标识
	 * @return 独立的数据库旧状态，缺失时为空
	 */
	private T readBeforeState(String id) {
		Object identifier = identifier(id);
		var manager = entityManager();
		var builder = manager.getCriteriaBuilder();
		var criteria = builder.createTupleQuery();
		var root = criteria.from(this.entityClass);
		var attributes = attributes();
		criteria
			.multiselect(attributes.stream().<Selection<?>>map(attribute -> root.get(attribute.getName())).toList());
		var entityType = manager.getMetamodel().entity(this.entityClass);
		var key = entityType.getId(entityType.getIdType().getJavaType());
		criteria.where(builder.equal(root.get(key.getName()), identifier));
		// 不触发调用方已修改实体的自动flush，投影值来自数据库，不复用一级缓存中的同一实例。
		var rows = manager.createQuery(criteria).setFlushMode(FlushModeType.COMMIT).getResultList();
		if (rows.isEmpty())
			return null;
		T entity = BeanUtils.instantiateClass(this.entityClass);
		copyTuple(rows.getFirst(), attributes, entity);
		afterLoad(entity);
		return entity;
	}

	/**
	 * @param ids 有界数据库主键
	 * @return 独立实体及批量装配后的绑定
	 */
	private List<T> readBeforeStates(Collection<Object> ids) {
		var manager = entityManager();
		var builder = manager.getCriteriaBuilder();
		var criteria = builder.createTupleQuery();
		var root = criteria.from(this.entityClass);
		var attributes = attributes();
		var type = manager.getMetamodel().entity(this.entityClass);
		var key = type.getId(type.getIdType().getJavaType());
		criteria.multiselect(attributes.stream().<Selection<?>>map(attribute -> root.get(attribute.getName())).toList())
			.where(root.get(key.getName()).in(ids));
		var result = new ArrayList<T>();
		for (var row : manager.createQuery(criteria).setFlushMode(FlushModeType.COMMIT).getResultList()) {
			var entity = BeanUtils.instantiateClass(this.entityClass);
			copyTuple(row, attributes, entity);
			result.add(entity);
		}
		afterLoadAll(result);
		return result;
	}

	/**
	 * @param id 外部String标识
	 * @return 数据库主键
	 */
	protected Object identifier(String id) {
		Class<?> idType = entityManager().getMetamodel().entity(this.entityClass).getIdType().getJavaType();
		if (UUID.class.equals(idType))
			return parseUuid(id);
		if (id == null || id.isBlank())
			throw new BusinessException(400, "INVALID_ID", "实体标识不能为空");
		return id;
	}

	/**
	 * @param entity 独立实体
	 * @return 模块显式选取的不可变业务快照；禁止返回托管实体
	 */
	protected abstract Object snapshot(T entity);

	/**
	 * @param entity 持久化实体
	 * @param operation CRUD语义
	 * @return 无调用者身份的普通变更来源
	 */
	protected DataChangeMetadataDTO defaultMetadata(T entity, String operation) {
		return new DataChangeMetadataDTO(this.entityClass.getSimpleName(), entity.getId(), operation, null, null, null,
				Map.of());
	}

	/**
	 * @param entity 已从数据库独立复制的实体，子类可批量装配聚合绑定。
	 */
	protected void afterLoad(T entity) {
	}

	/**
	 * @param entities 本次批量读取的独立对象，子类一次性装配关联，禁止逐实体查询。
	 */
	protected void afterLoadAll(List<T> entities) {
	}

	/**
	 * @param entity 新实体，关联写入须在此完成后再通知。
	 */
	protected void afterSave(T entity) {
	}

	/**
	 * @param entity 更新后实体，关联写入须在此完成后再通知。
	 */
	protected void afterUpdate(T entity) {
	}

	/**
	 * @param entities 已统一刷新新增的实体，聚合仓储可覆盖为批量关联写入。
	 */
	protected void afterBatchSave(List<T> entities) {
		for (T entity : entities)
			afterSave(entity);
	}

	/**
	 * @param entities 已统一刷新的更新实体，聚合仓储可覆盖为批量关联写入。
	 */
	protected void afterBatchUpdate(List<T> entities) {
		for (T entity : entities)
			afterUpdate(entity);
	}

	/**
	 * @param entity 删除前实体，关联清理须在删除主实体之前完成。
	 */
	protected void beforeDelete(T entity) {
	}

	/**
	 * @param entity 删除前实体，子类可执行必要的已定义关联清理。
	 */
	protected void afterDelete(T entity) {
	}

	/**
	 * @param entities 待删除完整聚合，子类可一次性清理关联。
	 */
	protected void beforeBatchDelete(List<T> entities) {
		for (T entity : entities)
			beforeDelete(entity);
	}

	/**
	 * @param entities 已删除实体，子类可执行批量后置处理。
	 */
	protected void afterBatchDelete(List<T> entities) {
		for (T entity : entities)
			afterDelete(entity);
	}

	/**
	 * @param entity 实际实体
	 * @param operation CRUD语义
	 * @param supplied 可空来源
	 * @return 与真实ID/版本对应的事件来源
	 */
	private DataChangeMetadataDTO source(T entity, String operation, DataChangeMetadataDTO supplied) {
		var metadata = supplied == null ? defaultMetadata(entity, operation) : supplied;
		Long version = metadata.resourceVersion();
		try {
			for (var attribute : attributes()) {
				PersistentAttribute field = new PersistentAttribute(attribute);
				if (field.isAnnotationPresent(jakarta.persistence.Version.class)) {
					field.trySetAccessible();
					var value = (Number) field.get(entity);
					version = value == null ? null : value.longValue();
				}
			}
		}
		catch (IllegalAccessException exception) {
			throw new IllegalStateException("实体版本读取失败", exception);
		}
		return new DataChangeMetadataDTO(metadata.resourceType(), entity.getId(), metadata.operation(),
				metadata.actor(), metadata.targetIdentity(), version, metadata.details());
	}

	/**
	 * @param before 旧实体
	 * @param after 新实体
	 * @param operation CRUD语义
	 * @param metadata 可空来源
	 */
	private void emit(T before, T after, String operation, DataChangeMetadataDTO metadata) {
		emitSnapshot(before == null ? null : capture(before), after, operation, metadata);
	}

	/**
	 * @param before 独立旧快照
	 * @param after 新实体
	 * @param operation CRUD语义
	 * @param metadata 可空来源
	 */
	private void emitSnapshot(Object before, T after, String operation, DataChangeMetadataDTO metadata) {
		try {
			notifyChange(before, snapshot(after), source(after, operation, metadata));
		}
		catch (RuntimeException exception) {
			logger.warn("仓储变更快照生成失败，分类={}", exception.getClass().getSimpleName());
		}
	}

	/**
	 * @param entity 独立实体
	 * @return 独立快照，辅助映射失败不改变业务写入结果
	 */
	private Object capture(T entity) {
		try {
			return snapshot(entity);
		}
		catch (RuntimeException exception) {
			logger.warn("仓储旧快照生成失败，分类={}", exception.getClass().getSimpleName());
			return null;
		}
	}

	/**
	 * @param entities 批量实体集合
	 */
	private void checkEntities(Collection<T> entities) {
		Objects.requireNonNull(entities, "实体集合不能为空");
		checkBatch(entities.size());
		if (entities.stream().anyMatch(Objects::isNull))
			throw new IllegalArgumentException("实体集合不能包含null");
	}

	/**
	 * @param size 写入数量
	 */
	private void checkBatch(int size) {
		if (size > BATCH_LIMIT)
			throw new BusinessException(400, "ENTITY_BATCH_LIMIT", "批量操作超过上限");
	}

	/**
	 * @return 有序的JPA标量字段；不反射任意类或展开懒加载关联
	 */
	private List<Attribute<? super T, ?>> attributes() {
		return entityManager().getMetamodel().entity(this.entityClass).getAttributes().stream().peek(attribute -> {
			if (attribute.getPersistentAttributeType() != Attribute.PersistentAttributeType.BASIC)
				throw new IllegalStateException("通用CRUD仅支持显式标量实体，关联由所属仓储实现");
		}).sorted(Comparator.comparing(Attribute::getName)).toList();
	}

	/**
	 * @param tuple 数据库投影
	 * @param attributes 持久化字段
	 * @param entity 新的独立实例
	 */
	private void copyTuple(Tuple tuple, List<Attribute<? super T, ?>> attributes, T entity) {
		try {
			for (int index = 0; index < attributes.size(); index++) {
				PersistentAttribute field = new PersistentAttribute(attributes.get(index));
				field.set(entity, tuple.get(index));
			}
		}
		catch (IllegalAccessException exception) {
			throw new IllegalStateException("实体投影复制失败", exception);
		}
	}

	/**
	 * 只修改聚合关联或显式保存相同值时，也按原有约定推进Version。
	 * @param merged 合并并刷新后的对象
	 * @param before 数据库旧状态
	 */
	private void advanceVersionIfUnchanged(T merged, T before) {
		try {
			var type = entityManager().getMetamodel().entity(this.entityClass);
			var key = type.getId(type.getIdType().getJavaType());
			for (var attribute : attributes()) {
				PersistentAttribute field = new PersistentAttribute(attribute);
				if (!field.isAnnotationPresent(jakarta.persistence.Version.class))
					continue;
				field.trySetAccessible();
				Object previous = field.get(before);
				if (Objects.equals(field.get(merged), previous)) {
					String name = attribute.getName();
					int changed = update(
							"update " + type.getName() + " e set e." + name + "=e." + name + "+1 where e."
									+ key.getName() + "=:id and e." + name + "=:version",
							"id", identifier(before.getId()), "version", previous);
					if (changed != 1)
						throw new BusinessException(409, "VERSION_CONFLICT", "实体已被修改，请刷新后重试");
					T refreshed = entityManager().find(this.entityClass, identifier(before.getId()));
					copyVersion(refreshed, merged);
				}
			}
		}
		catch (IllegalAccessException exception) {
			throw new IllegalStateException("实体版本读取失败", exception);
		}
	}

	/**
	 * @param source 刷新后的实体
	 * @param target 调用方独立对象
	 */
	private void copyVersion(T source, T target) {
		try {
			for (var attribute : attributes()) {
				PersistentAttribute field = new PersistentAttribute(attribute);
				if (field.isAnnotationPresent(jakarta.persistence.Version.class)) {
					field.trySetAccessible();
					field.set(target, field.get(source));
				}
			}
		}
		catch (IllegalAccessException exception) {
			throw new IllegalStateException("实体版本复制失败", exception);
		}
	}

	/**
	 * @param expected 调用方实体
	 * @param current 数据库真实状态
	 */
	private void verifyVersion(T expected, T current) {
		try {
			for (var attribute : attributes()) {
				PersistentAttribute field = new PersistentAttribute(attribute);
				if (field.isAnnotationPresent(jakarta.persistence.Version.class)) {
					field.trySetAccessible();
					if (!Objects.equals(field.get(expected), field.get(current)))
						throw new BusinessException(409, "VERSION_CONFLICT", "实体已被修改，请刷新后重试");
				}
			}
		}
		catch (IllegalAccessException exception) {
			throw new IllegalStateException("实体版本读取失败", exception);
		}
	}

	/**
	 * @param entity 写入对象
	 * @param before 可空旧对象
	 * @param metadata 可空可信来源
	 */
	private void stamp(T entity, T before, DataChangeMetadataDTO metadata) {
		var time = java.time.LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
		var actor = metadata == null ? null : metadata.actor();
		if (entity instanceof SupportRecordCreator creator) {
			if (before instanceof SupportRecordCreator original) {
				creator.setCreator(original.getCreator());
				creator.setCreatorId(original.getCreatorId());
				creator.setCreateTime(original.getCreateTime());
			}
			else {
				creator.setCreateTime(time);
				if (actor != null) {
					creator.setCreatorId(actor.subject());
					creator.setCreator((actor.displayName() == null || actor.displayName().isBlank()) ? actor.username()
							: actor.displayName());
				}
			}
		}
		if (entity instanceof SupportRecordUpdater updater) {
			updater.setUpdateTime(time);
			if (actor != null) {
				updater.setUpdaterId(actor.subject());
				updater.setUpdater((actor.displayName() == null || actor.displayName().isBlank()) ? actor.username()
						: actor.displayName());
			}
		}
	}

	@Override
	public Optional<T> findById(String id) {
		Optional<T> entity = entities().findById(identifier(id));
		entity.ifPresent(this::afterLoad);
		return entity;
	}

	@Override
	public boolean existsById(String id) {
		return entities().existsById(identifier(id));
	}

	@Override
	public List<T> findAll() {
		return findAll(Sort.by("id"));
	}

	@Override
	public List<T> findAll(Sort sort) {
		List<T> result = bounded(entities().findAll(PageRequest.of(0, READ_LIMIT + 1, sort)).getContent());
		afterLoadAll(result);
		return result;
	}

	@Override
	public Page<T> findAll(Pageable pageable) {
		return entities().findAll(pageable);
	}

	@Override
	public List<T> findAllById(Iterable<String> ids) {
		List<String> keys = boundedInput(ids);
		return entities().findAllById(keys.stream().map(this::identifier).toList());
	}

	@Override
	public long count() {
		return entities().count();
	}

	@Override
	@Transactional
	public <S extends T> List<S> saveAll(Iterable<S> entities) {
		List<S> items = boundedInput(entities);
		if (items.isEmpty())
			return List.of();
		for (S entity : items)
			if (entity.getId() == null)
				entity.setId(UUID.randomUUID().toString());
		checkDuplicateIds(items);
		Map<String, T> previous = readBeforeStates(items.stream().map(item -> identifier(item.getId())).toList())
			.stream()
			.collect(Collectors.toMap(BaseEntity::getId, Function.identity()));
		List<Object> snapshots = new ArrayList<>();
		for (S entity : items) {
			T before = previous.get(entity.getId());
			if (before != null)
				verifyVersion(entity, before);
			snapshots.add(before == null ? null : capture(before));
			stamp(entity, before, null);
		}
		List<S> saved = entities().saveAll(items);
		entityManager().flush();
		List<T> created = new ArrayList<>();
		List<T> changed = new ArrayList<>();
		for (int index = 0; index < items.size(); index++) {
			S entity = items.get(index);
			T before = previous.get(entity.getId());
			if (before != null)
				advanceVersionIfUnchanged(saved.get(index), before);
			copyVersion(saved.get(index), entity);
			(before == null ? created : changed).add(entity);
		}
		afterBatchSave(created);
		afterBatchUpdate(changed);
		for (int index = 0; index < items.size(); index++) {
			S entity = items.get(index);
			emitSnapshot(snapshots.get(index), entity, previous.containsKey(entity.getId()) ? "UPDATE" : "CREATE",
					null);
		}
		afterLoadAll(new ArrayList<T>(saved));
		return saved;
	}

	@Override
	@Transactional
	public <S extends T> S saveAndFlush(S entity) {
		S saved = save(entity);
		flush();
		return saved;
	}

	@Override
	@Transactional
	public <S extends T> List<S> saveAllAndFlush(Iterable<S> entities) {
		List<S> saved = saveAll(entities);
		flush();
		return saved;
	}

	@Override
	@Transactional
	public void flush() {
		entities().flush();
	}

	@Override
	@Transactional
	public void deleteById(String id) {
		delete(id);
	}

	@Override
	@Transactional
	public void deleteAllById(Iterable<? extends String> ids) {
		delete(boundedInput(ids).toArray(String[]::new));
	}

	@Override
	@Transactional
	public void deleteAll(Iterable<? extends T> entities) {
		delete(new ArrayList<T>(boundedInput(entities)));
	}

	@Override
	@Transactional
	public void deleteAll() {
		List<T> items = entities().findAll(PageRequest.of(0, BATCH_LIMIT + 1)).getContent();
		checkBatch(items.size());
		delete(items);
	}

	/**
	 * 逐实体执行删除，以保留关联清理、版本与事件；不采用绕过实体生命周期的批量JPQL。
	 */
	@Override
	@Transactional
	public void deleteAllInBatch(Iterable<T> entities) {
		deleteAll(entities);
	}

	@Override
	@Transactional
	public void deleteAllByIdInBatch(Iterable<String> ids) {
		deleteAllById(ids);
	}

	@Override
	@Transactional
	public void deleteAllInBatch() {
		deleteAll();
	}

	@Override
	@Deprecated
	public T getOne(String id) {
		return getReferenceById(id);
	}

	@Override
	@Deprecated
	public T getById(String id) {
		return getReferenceById(id);
	}

	@Override
	public T getReferenceById(String id) {
		return entities().getReferenceById(identifier(id));
	}

	@Override
	public <S extends T> Optional<S> findOne(Example<S> example) {
		return entities().findOne(example);
	}

	@Override
	public <S extends T> List<S> findAll(Example<S> example) {
		return bounded(entities().findAll(example, PageRequest.of(0, READ_LIMIT + 1)).getContent());
	}

	@Override
	public <S extends T> List<S> findAll(Example<S> example, Sort sort) {
		return bounded(entities().findAll(example, PageRequest.of(0, READ_LIMIT + 1, sort)).getContent());
	}

	@Override
	public <S extends T> Page<S> findAll(Example<S> example, Pageable pageable) {
		return entities().findAll(example, pageable);
	}

	@Override
	public <S extends T> long count(Example<S> example) {
		return entities().count(example);
	}

	@Override
	public <S extends T> boolean exists(Example<S> example) {
		return entities().exists(example);
	}

	@Override
	public <S extends T, R> R findBy(Example<S> example,
			Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
		return entities().findBy(example, queryFunction);
	}

	/**
	 * @param items 读取结果
	 * @return 未超过上限的结果
	 */
	private <S> List<S> bounded(List<S> items) {
		if (items.size() > READ_LIMIT)
			throw new BusinessException(409, "ENTITY_READ_LIMIT", "实体数量超过通用查询上限，请使用分页查询");
		return items;
	}

	/**
	 * @param input 有限输入
	 * @return 至多500项的输入副本
	 */
	private <S> List<S> boundedInput(Iterable<S> input) {
		Objects.requireNonNull(input, "输入集合不能为空");
		List<S> items = new ArrayList<>();
		for (S item : input) {
			items.add(Objects.requireNonNull(item, "集合不能包含null"));
			checkBatch(items.size());
		}
		return items;
	}

	/**
	 * @param items 单次批量写入，不允许同一实体重复出现
	 */
	private void checkDuplicateIds(List<? extends T> items) {
		List<String> ids = items.stream().map(BaseEntity::getId).filter(Objects::nonNull).toList();
		if (new HashSet<>(ids).size() != ids.size())
			throw new BusinessException(400, "DUPLICATE_ENTITY_ID", "批量实体包含重复标识");
	}

	/**
	 * 统一访问JPA字段/属性映射，仅用于已声明的实体元模型。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private static final class PersistentAttribute {

		private final Attribute<?, ?> attribute;

		/**
		 * @param attribute JPA已解析属性
		 */
		PersistentAttribute(Attribute<?, ?> attribute) {
			this.attribute = attribute;
		}

		/**
		 * @param annotation 注解类型
		 * @return 映射成员是否声明该注解
		 */
		boolean isAnnotationPresent(Class<? extends java.lang.annotation.Annotation> annotation) {
			return ((java.lang.reflect.AnnotatedElement) this.attribute.getJavaMember())
				.isAnnotationPresent(annotation);
		}

		/**
		 * @return 成员是否可访问
		 */
		boolean trySetAccessible() {
			return ((java.lang.reflect.AccessibleObject) this.attribute.getJavaMember()).trySetAccessible();
		}

		/**
		 * @param entity 目标实体
		 * @return 已映射值
		 * @throws IllegalAccessException 成员不可访问
		 */
		Object get(Object entity) throws IllegalAccessException {
			trySetAccessible();
			if (this.attribute.getJavaMember() instanceof Field field)
				return field.get(entity);
			try {
				return ((java.lang.reflect.Method) this.attribute.getJavaMember()).invoke(entity);
			}
			catch (java.lang.reflect.InvocationTargetException exception) {
				throw new IllegalStateException("实体属性读取失败", exception);
			}
		}

		/**
		 * @param entity 目标实体
		 * @param value 属性值
		 * @throws IllegalAccessException 成员不可访问
		 */
		void set(Object entity, Object value) throws IllegalAccessException {
			trySetAccessible();
			if (this.attribute.getJavaMember() instanceof Field field)
				field.set(entity, value);
			else
				new org.springframework.beans.BeanWrapperImpl(entity).setPropertyValue(this.attribute.getName(), value);
		}

	}

}
