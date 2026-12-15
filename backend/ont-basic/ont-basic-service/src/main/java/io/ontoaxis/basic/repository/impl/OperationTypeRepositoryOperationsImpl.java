package io.ontoaxis.basic.repository.impl;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/**
 * 使用JPA维护操作类型，返回不可变业务快照；事务与并发规则由完整业务用例负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class OperationTypeRepositoryOperationsImpl implements OperationTypeRepositoryOperations {

	private final Optional<EntityManager> entityManager;

	private final ObjectProvider<OperationTypeRepository> operationTypeRepositoryProvider;

	private final ApplicationEventPublisher applicationEventPublisher;

	/**
	 * @param entityManager Spring Data 提供的事务感知实体管理器，未配置数据库时为空
	 * @param operationTypeRepositoryProvider 延迟获取当前片段所属的 Spring Data 仓储，避免循环依赖
	 * @param applicationEventPublisher 实体变更及审计事件发布器
	 */
	public OperationTypeRepositoryOperationsImpl(Optional<EntityManager> entityManager,
			ObjectProvider<OperationTypeRepository> operationTypeRepositoryProvider,
			ApplicationEventPublisher applicationEventPublisher) {
		this.entityManager = entityManager;
		this.operationTypeRepositoryProvider = operationTypeRepositoryProvider;
		this.applicationEventPublisher = applicationEventPublisher;
	}

	/**
	 * @return 基础模块使用的实体仓储
	 */
	private OperationTypeRepository requireRepository() {
		requireEntityManager();
		return this.operationTypeRepositoryProvider.getObject();
	}

	/**
	 * @return 当前事务共享的实体管理器，缺少数据库时按业务场景拒绝访问
	 */
	private EntityManager requireEntityManager() {
		return this.entityManager
			.orElseThrow(() -> new BusinessException(503, "OPERATION_TYPE_UNAVAILABLE", "操作类型服务暂不可用，请配置业务数据库"));
	}

	@Override
	public AccessPage<OperationTypeDTO> findTypes(String q, int page, int pageSize) {
		Page<SysOperationType> result = requireRepository().findAll(
				(root, query, builder) -> builder.or(
						builder.gt(builder.locate(builder.lower(root.get("code")), q.toLowerCase(Locale.ROOT)), 0),
						builder.gt(builder.locate(builder.lower(root.get("name")), q.toLowerCase(Locale.ROOT)), 0)),
				PageRequest.of(page - 1, pageSize, Sort.by("sortOrder", "code")));
		return new AccessPage<>(result.getContent().stream().map(this::snapshot).toList(), result.getTotalElements());
	}

	@Override
	public List<OperationTypeDTO> findOperationTypes() {
		List<SysOperationType> rows = requireRepository().findFirst501ByOrderBySortOrderAscCodeAsc();
		if (rows.size() > 500)
			throw new BusinessException(503, "OPERATION_TYPE_LIMIT", "操作类型目录超出上限");
		return rows.stream().map(this::snapshot).toList();
	}

	@Override
	public long countOperationTypes() {
		return requireRepository().count();
	}

	@Override
	public Optional<OperationTypeDTO> findOperationTypeById(String id) {
		return requireRepository().findById(UuidIdentifier.normalize(id)).map(this::snapshot);
	}

	@Override
	public Map<String, OperationTypeDTO> findByIds(Set<String> ids) {
		if (ids.size() > 50)
			throw new IllegalArgumentException("操作类型数量超出上限");
		return requireRepository().findAllById(ids.stream().map(UuidIdentifier::normalize).toList())
			.stream()
			.map(this::snapshot)
			.collect(Collectors.toUnmodifiableMap(OperationTypeDTO::id, java.util.function.Function.identity()));
	}

	@Override
	public boolean existsCode(String code) {
		return requireRepository().existsByCode(code);
	}

	@Override
	public void insert(OperationTypeDTO type, WriteMetadataDTO metadata) {
		SysOperationType row = new SysOperationType();
		row.setId(UuidIdentifier.normalize(type.id()).toString());
		row.setCode(type.code());
		row.setName(type.name());
		row.setDescription(type.description());
		row.setBuiltin(type.builtin());
		row.setEnabled(type.enabled());
		row.setSortOrder(type.sortOrder());
		metadata.applyRecordActor(row, true);
		requireRepository().saveAndFlush(row);
		OperationTypeDTO after = snapshot(row);
		SystemAuditEvents.publish(this.applicationEventPublisher, SysOperationType.class, null, after,
				changeMetadata(after, "CREATE", metadata));
	}

	@Override
	public boolean update(OperationTypeDTO type, int expectedVersion, WriteMetadataDTO metadata) {
		SysOperationType row = requireRepository().find(UuidIdentifier.normalize(type.id()));
		if (row == null || row.getVersion() != expectedVersion)
			return false;
		OperationTypeDTO before = snapshot(row);
		row.setName(type.name());
		row.setDescription(type.description());
		row.setEnabled(type.enabled());
		row.setSortOrder(type.sortOrder());
		metadata.applyRecordActor(row, false);
		requireRepository().saveAndFlush(row);
		if (row.getVersion() == expectedVersion)
			requireEntityManager().lock(row, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
		OperationTypeDTO after = snapshot(row);
		SystemAuditEvents.publish(this.applicationEventPublisher, SysOperationType.class, before, after,
				changeMetadata(after, "UPDATE", metadata));
		return true;
	}

	@Override
	public boolean isReferenced(String id) {
		return requireEntityManager()
			.createQuery("select count(m) from SysMenuOperation m where m.operationTypeId=:id", Long.class)
			.setParameter("id", UuidIdentifier.normalize(id))
			.getSingleResult() > 0;
	}

	@Override
	public boolean deleteType(String id, WriteMetadataDTO metadata) {
		SysOperationType row = requireRepository().find(UuidIdentifier.normalize(id));
		if (row == null)
			return false;
		OperationTypeDTO before = snapshot(row);
		requireRepository().delete(row);
		SystemAuditEvents.publish(this.applicationEventPublisher, SysOperationType.class, before, null,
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
