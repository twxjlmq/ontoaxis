package io.ontoaxis.basic.service.impl;

import java.util.LinkedHashMap;
import java.util.Map;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.audit.ChangeAuditLogService;
import io.ontoaxis.core.dto.DataChangeMetadataDTO;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.event.AbstractDataChangeListener;
import io.ontoaxis.core.event.DataChangeEvent;
import io.ontoaxis.basic.dto.MenuDTO;
import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.basic.dto.RoleDataScopeSnapshotDTO;
import io.ontoaxis.basic.dto.RoleDTO;

/**
 * 消费基础模块已提交的可审计变更，显式挑选白名单字段，不反射整个对象。
 * <p>
 * 审计标识只决定本消费者是否处理。其他模块可增加自己的消费者， 不需修改通用 CRUD 父类或发布组件。持久化故障由公共监听边界隔离。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@org.springframework.stereotype.Component
public final class SystemChangeAuditLogListener extends AbstractDataChangeListener {

	private final ChangeAuditLogService changeAuditLogService;

	/**
	 * @param changeAuditLogService 独立事务审计持久化用例
	 */
	public SystemChangeAuditLogListener(ChangeAuditLogService changeAuditLogService) {
		this.changeAuditLogService = changeAuditLogService;
	}

	@Override
	protected void handleChange(DataChangeEvent change) {
		Object resource = change.after() == null ? change.before() : change.after();
		if (!(resource instanceof Auditable) || !supports(resource)) {
			return;
		}
		DataChangeMetadataDTO metadata = change.metadata();
		if (metadata.actor() == null)
			return;
		this.changeAuditLogService.recordChange(new ChangeAuditLogDTO(metadata.resourceType(), metadata.resourceId(),
				metadata.operation(), metadata.actor(), metadata.operation() + " " + metadata.resourceId(),
				snapshot(change.before(), previousDetails(metadata)), snapshot(change.after(), metadata.details()),
				metadata.targetIdentity(), metadata.resourceVersion()));
	}

	/**
	 * @param metadata 已冻结的前后权限事实 @return 变更前对应的白名单补充信息
	 */
	private Map<String, Object> previousDetails(DataChangeMetadataDTO metadata) {
		if (!metadata.details().containsKey("previousPermissionCodes"))
			return metadata.details();
		var details = new LinkedHashMap<>(metadata.details());
		details.put("permissionCodes", metadata.details().get("previousPermissionCodes"));
		return Map.copyOf(details);
	}

	/**
	 * 只消费本模块明确支持的快照类型，不因未知对象实现标识而序列化其全部字段。
	 * @param resource 业务快照
	 * @return 本模块是否有白名单映射
	 */
	private boolean supports(Object resource) {
		return resource instanceof MenuDTO || resource instanceof OperationTypeDTO || resource instanceof RoleDTO
				|| resource instanceof RoleDataScopeSnapshotDTO;
	}

	/**
	 * 选择当前资源类型允许记录的字段，删除保留原值，新增不伪造历史值。
	 * @param resource 不可变业务快照
	 * @param details 业务补充事实，仅角色权限编码被选取
	 * @return 可序列化白名单对象，缺少快照时为空
	 */
	private Map<String, Object> snapshot(Object resource, Map<String, Object> details) {
		if (resource == null) {
			return null;
		}
		if (resource instanceof MenuDTO menu) {
			Map<String, Object> state = new LinkedHashMap<>();
			state.put("id", menu.id());
			state.put("parentId", menu.parentId());
			state.put("menuType", menu.menuType());
			state.put("name", menu.name());
			state.put("icon", menu.icon());
			state.put("sortOrder", menu.sortOrder());
			state.put("enabled", menu.enabled());
			state.put("entryCode", menu.entryCode());
			state.put("version", menu.version());
			state.put("routePath", menu.routePath());
			state.put("accessPermissionCode", menu.accessPermissionCode());
			state.put("operations", menu.operations());
			return state;
		}
		if (resource instanceof OperationTypeDTO type) {
			return Map.of("id", type.id(), "code", type.code(), "name", type.name(), "description", type.description(),
					"builtin", type.builtin(), "enabled", type.enabled(), "sortOrder", type.sortOrder(), "version",
					type.version());
		}
		if (resource instanceof RoleDTO role) {
			return Map.of("roleId", role.id(), "code", role.code(), "name", role.name(), "enabled", role.enabled(),
					"builtin", role.builtin(), "version", role.version(), "permissionCodes",
					details.getOrDefault("permissionCodes", java.util.List.of()));
		}
		if (resource instanceof RoleDataScopeSnapshotDTO model) {
			return Map.of("issuer", model.scope().issuer(), "mode", model.scope().mode().name(), "version",
					model.scope().version(), "userIds",
					model.targets().users().stream().map(user -> user.id()).toList(), "departmentIds",
					model.targets().departments().stream().map(department -> department.id()).toList());
		}
		throw new IllegalArgumentException("未声明资源审计白名单");
	}

}
