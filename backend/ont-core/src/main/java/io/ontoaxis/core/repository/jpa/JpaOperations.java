package io.ontoaxis.core.repository.jpa;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.TypedQuery;

import io.ontoaxis.core.dto.DataChangeMetadataDTO;
import io.ontoaxis.core.event.DataChangeEvent;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ResolvableType;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import org.springframework.orm.jpa.SharedEntityManagerCreator;

/**
 * 为复合键及特殊关联仓储提供共享EntityManager、参数化查询和事件技术操作。
 * <p>
 * 不创建业务事务或锁，不持有跨请求实体；调用方完整业务用例负责事务，批量JPQL执行后清理持久化上下文以免重读旧状态。
 * </p>
 *
 * @param <T> 持久化实体类型
 * @param <ID> 实体主键类型
 * @author 乌草坡
 * @since 0.1.0
 */
public class JpaOperations<T, ID> {

	private Optional<EntityManager> entityManager = Optional.empty();

	private SimpleJpaRepository<T, ID> simpleJpaRepository;

	protected final Class<T> entityClass;

	private final Supplier<? extends RuntimeException> unavailable;

	private ApplicationEventPublisher applicationEventPublisher;

	/**
	 * 公共事件依赖由Spring统一注入，具体仓储不需要重复保存发布器。
	 * @param publisher Spring原生事件发布器
	 */
	@Autowired
	protected final void setApplicationEventPublisher(ApplicationEventPublisher publisher) {
		this.applicationEventPublisher = Objects.requireNonNull(publisher);
	}

	/**
	 * 在实际写入成功后发布不可变快照；辅助通知异常不能改变业务结果。
	 * @param before 变更前快照
	 * @param after 变更后快照
	 * @param metadata 可信变更事实
	 */
	protected final void notifyChange(Object before, Object after, DataChangeMetadataDTO metadata) {
		try {
			this.applicationEventPublisher.publishEvent(new DataChangeEvent(before, after, metadata));
		}
		catch (RuntimeException exception) {
			org.slf4j.LoggerFactory.getLogger(getClass()).warn("变更通知生成失败，分类={}", exception.getClass().getSimpleName());
		}
	}

	/**
	 * @param entity 新增快照
	 * @param writer 实际写入
	 * @param metadata 可信变更事实
	 * @return 新增快照
	 */
	protected final Object insert(Object entity, java.util.function.Consumer<Object> writer,
			DataChangeMetadataDTO metadata) {
		writer.accept(entity);
		notifyChange(null, entity, metadata);
		return entity;
	}

	/**
	 * @param before 原快照
	 * @param writer 实际更新及新快照
	 * @param metadata 新快照对应的可信变更事实
	 * @return 新快照
	 */
	protected final Object update(Object before, Supplier<Object> writer,
			java.util.function.Function<Object, DataChangeMetadataDTO> metadata) {
		Object after = writer.get();
		try {
			notifyChange(before, after, metadata.apply(after));
		}
		catch (RuntimeException exception) {
			org.slf4j.LoggerFactory.getLogger(getClass()).warn("变更元数据生成失败，分类={}", exception.getClass().getSimpleName());
		}
		return after;
	}

	/**
	 * @param before 删除前快照
	 * @param writer 实际删除
	 * @param metadata 可信变更事实
	 */
	protected final void delete(Object before, Runnable writer, DataChangeMetadataDTO metadata) {
		writer.run();
		notifyChange(before, null, metadata);
	}

	/**
	 * 从具体仓储泛型推导实体类型，支持中间泛型基类及Spring类代理。
	 * @param unavailable 模块数据库缺失策略
	 */
	@SuppressWarnings("unchecked")
	protected JpaOperations(Supplier<? extends RuntimeException> unavailable) {
		Class<?> resolved = ResolvableType.forClass(getClass()).as(JpaOperations.class).getGeneric(0).resolve();
		if (resolved == null || resolved == Object.class)
			throw new IllegalStateException("仓储必须声明具体实体泛型");
		this.entityClass = (Class<T>) resolved;
		this.unavailable = Objects.requireNonNull(unavailable);
	}

	/**
	 * @param factory 可缺省的JPA工厂，创建事务感知代理而非独立连接。
	 */
	@Autowired
	protected final void setEntityManagerFactory(Optional<EntityManagerFactory> factory) {
		this.entityManager = factory.map(SharedEntityManagerCreator::createSharedEntityManager);
		this.simpleJpaRepository = this.entityManager
			.map(manager -> new SimpleJpaRepository<T, ID>(this.entityClass, manager))
			.orElse(null);
	}

	/**
	 * @return 当前事务的共享实体管理器；缺失时按模块策略拒绝。
	 */
	protected final EntityManager entityManager() {
		return this.entityManager.orElseThrow(this.unavailable);
	}

	/**
	 * @return 是否装配JPA，不代表数据库网络健康。
	 */
	protected final boolean hasEntityManager() {
		return this.entityManager.isPresent();
	}

	/**
	 * @return Spring Data JPA通用实体操作；业务规则仍由所属服务负责。
	 */
	protected final SimpleJpaRepository<T, ID> entities() {
		entityManager();
		return this.simpleJpaRepository;
	}

	/**
	 * 构造参数化JPQL，不拼接用户SQL文本。
	 * @param jpql 固定查询表达式
	 * @param resultType 结果类型
	 * @param parameters 成对的参数名称和值
	 * @param <R> 结果类型
	 * @return 已绑定查询
	 */
	protected final <R> TypedQuery<R> query(String jpql, Class<R> resultType, Object... parameters) {
		TypedQuery<R> query = entityManager().createQuery(jpql, resultType);
		for (int index = 0; index < parameters.length; index += 2) {
			query.setParameter((String) parameters[index], parameters[index + 1]);
		}
		return query;
	}

	/**
	 * 新增实体并刷新以确认约束及使同事务JDBC查询可见。
	 * @param entity 新的持久化状态
	 */
	protected final void persist(T entity) {
		entityManager().persist(entity);
		entityManager().flush();
	}

	/**
	 * 执行带条件的批量JPQL；先刷新，再清理旧缓存，不能覆盖后续版本检查结果。
	 * @param jpql 固定写语句
	 * @param parameters 成对参数
	 * @return 实际受影响行数
	 */
	protected final int update(String jpql, Object... parameters) {
		EntityManager manager = entityManager();
		manager.flush();
		var query = manager.createQuery(jpql);
		for (int index = 0; index < parameters.length; index += 2) {
			query.setParameter((String) parameters[index], parameters[index + 1]);
		}
		int changed = query.executeUpdate();
		manager.clear();
		return changed;
	}

	/**
	 * 仅用于PostgreSQL并发幂等upsert，SQL留在对应仓储，不能另开事务或连接。
	 * @param sql 固定参数化原生语句
	 * @param parameters 成对参数
	 * @return 实际受影响行数
	 */
	protected final int nativeUpdate(String sql, Object... parameters) {
		EntityManager manager = entityManager();
		manager.flush();
		var query = manager.createNativeQuery(sql);
		for (int index = 0; index < parameters.length; index += 2) {
			query.setParameter((String) parameters[index], parameters[index + 1]);
		}
		int changed = query.executeUpdate();
		manager.clear();
		return changed;
	}

	/**
	 * 将公开字符串在数据库边界转换为严格UUID。
	 * @param id 规范字符串主键
	 * @return UUID主键
	 */
	protected final UUID parseUuid(String id) {
		try {
			if (id == null || id.isBlank())
				throw new IllegalArgumentException();
			UUID identifier = UUID.fromString(id);
			if (!identifier.toString().equalsIgnoreCase(id))
				throw new IllegalArgumentException();
			return identifier;
		}
		catch (IllegalArgumentException exception) {
			throw new BusinessException(400, "INVALID_ID", "标识必须为UUID");
		}
	}

	/**
	 * @param id 规范UUID字符串 @return 校验后的String主键
	 */
	protected final String stringIdentifier(String id) {
		return parseUuid(id).toString();
	}

}
