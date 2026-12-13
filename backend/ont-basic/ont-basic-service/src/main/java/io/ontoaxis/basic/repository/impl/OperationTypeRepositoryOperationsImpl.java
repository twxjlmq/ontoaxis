package io.ontoaxis.basic.repository.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysOperationType;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.OperationTypeRepository;
import io.ontoaxis.basic.repository.OperationTypeRepositoryOperations;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护操作类型，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class OperationTypeRepositoryOperationsImpl implements OperationTypeRepositoryOperations {

	private Optional<EntityManager> entityManager = Optional.empty();

	private ObjectProvider<OperationTypeRepository> repositoryProvider;

	private ApplicationEventPublisher eventPublisher;

	/**
	 * @param factory 可缺省的 Spring JPA 实体工厂
	 * @param repositoryProvider Spring Data 仓储，调用时获取以避免片段装配循环
	 * @param eventPublisher 基础模块审计事件发布器
	 */
	@Autowired
	void configureJpa(Optional<EntityManagerFactory> factory,
			ObjectProvider<OperationTypeRepository> repositoryProvider, ApplicationEventPublisher eventPublisher) {
		this.entityManager = factory.map(SharedEntityManagerCreator::createSharedEntityManager);
		this.repositoryProvider = repositoryProvider;
		this.eventPublisher = eventPublisher;
	}

	/**
	 * @return 基础模块使用的实体仓储
	 */
	private OperationTypeRepository entities() {
		entityManager();
		return this.repositoryProvider.getObject();
	}

	private EntityManager entityManager() {
		return this.entityManager
			.orElseThrow(() -> new BusinessException(503, "OPERATION_TYPE_UNAVAILABLE", "操作类型服务暂不可用，请配置业务数据库"));
	}

	@Override
	public AccessPage<OperationTypeDTO> findTypes(String q, int page, int pageSize) {
		var result = entities().findAll(
				(root, query, builder) -> builder.or(
						builder.gt(builder.locate(builder.lower(root.get("code")), q.toLowerCase(Locale.ROOT)), 0),
						builder.gt(builder.locate(builder.lower(root.get("name")), q.toLowerCase(Locale.ROOT)), 0)),
				PageRequest.of(page - 1, pageSize, Sort.by("sortOrder", "code")));
		return new AccessPage<>(result.getContent().stream().map(this::snapshot).toList(), result.getTotalElements());
	}

	@Override
	public List<OperationTypeDTO> findOperationTypes() {
		var rows = entities().findFirst501ByOrderBySortOrderAscCodeAsc();
		if (rows.size() > 500)
			throw new BusinessException(503, "OPERATION_TYPE_LIMIT", "操作类型目录超出上限");
		return rows.stream().map(this::snapshot).toList();
	}

	@Override
	public Optional<OperationTypeDTO> findOperationTypeById(String id) {
		return entities().findById(UuidIdentifier.normalize(id)).map(this::snapshot);
	}

	@Override
	public Map<String, OperationTypeDTO> findByIds(Set<String> ids) {
		if (ids.size() > 50)
			throw new IllegalArgumentException("操作类型数量超出上限");
		return entities().findAllById(ids.stream().map(UuidIdentifier::normalize).toList())
			.stream()
			.map(this::snapshot)
			.collect(Collectors.toUnmodifiableMap(OperationTypeDTO::id, java.util.function.Function.identity()));
	}

	@Override
	public boolean existsCode(String code) {
		return entities().existsByCode(code);
	}

	@Override
	public void insert(OperationTypeDTO type, WriteMetadataDTO metadata) {
		var row = new SysOperationType();
		row.setId(UuidIdentifier.normalize(type.id()).toString());
		row.setCode(type.code());
		row.setName(type.name());
		row.setDescription(type.description());
		row.setBuiltin(type.builtin());
		row.setEnabled(type.enabled());
		row.setSortOrder(type.sortOrder());
		metadata.applyRecordActor(row, true);
		entities().saveAndFlush(row);
		var after = snapshot(row);
		SystemAuditEvents.publish(this.eventPublisher, SysOperationType.class, null, after,
				changeMetadata(after, "CREATE", metadata));
	}

	@Override
	public boolean update(OperationTypeDTO type, int expectedVersion, WriteMetadataDTO metadata) {
		var row = entities().find(UuidIdentifier.normalize(type.id()));
		if (row == null || row.getVersion() != expectedVersion)
			return false;
		var before = snapshot(row);
		row.setName(type.name());
		row.setDescription(type.description());
		row.setEnabled(type.enabled());
		row.setSortOrder(type.sortOrder());
		metadata.applyRecordActor(row, false);
		entities().saveAndFlush(row);
		if (row.getVersion() == expectedVersion)
			entityManager().lock(row, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
		var after = snapshot(row);
		SystemAuditEvents.publish(this.eventPublisher, SysOperationType.class, before, after,
				changeMetadata(after, "UPDATE", metadata));
		return true;
	}

	@Override
	public boolean isReferenced(String id) {
		return entityManager()
			.createQuery("select count(m) from SysMenuOperation m where m.operationTypeId=:id", Long.class)
			.setParameter("id", UuidIdentifier.normalize(id))
			.getSingleResult() > 0;
	}

	@Override
	public boolean deleteType(String id, WriteMetadataDTO metadata) {
		var row = entities().find(UuidIdentifier.normalize(id));
		if (row == null)
			return false;
		var before = snapshot(row);
		entities().delete(row);
		SystemAuditEvents.publish(this.eventPublisher, SysOperationType.class, before, null,
				changeMetadata(before, "DELETE", metadata));
		return true;
	}

	/**
	 * @param type 独立快照
	 * @param operation 业务操作
	 * @param metadata 可信来源
	 * @return 事件来源
	 */
	private DataChangeMetadataDTO changeMetadata(OperationTypeDTO type, String operation, WriteMetadataDTO metadata) {
		return new DataChangeMetadataDTO("OPERATION_TYPE", type.id(), operation,
				metadata == null ? null : metadata.actor(), null, (long) type.version(), Map.of());
	}

	/**
	 * @param row 持久化状态
	 * @return 不可变操作类型快照
	 */
	private OperationTypeDTO snapshot(SysOperationType row) {
		return new OperationTypeDTO(row.getId().toString(), row.getCode(), row.getName(), row.getDescription(),
				row.getBuiltin(), row.getEnabled(), row.getSortOrder(), row.getVersion());
	}

}
