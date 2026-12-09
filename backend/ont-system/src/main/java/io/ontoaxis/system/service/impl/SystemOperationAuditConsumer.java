package io.ontoaxis.system.service.impl;

import java.util.LinkedHashMap;
import java.util.Map;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.platform.dto.DataChangeMetadataDTO;
import io.ontoaxis.platform.dto.OperationAuditDTO;
import io.ontoaxis.platform.event.DataChangeConsumer;
import io.ontoaxis.platform.event.DataChangeEvent;
import io.ontoaxis.system.model.MenuModel;
import io.ontoaxis.system.model.OperationTypeModel;
import io.ontoaxis.system.model.RoleDataScopeModel;
import io.ontoaxis.system.model.RoleModel;

/**
 * 消费 system 模块已提交的可审计变更，显式挑选白名单字段，不反射整个对象。
 * <p>
 * 审计标识只决定本消费者是否处理。其他模块可增加自己的消费者， 不需修改通用 CRUD 父类或发布组件。持久化故障由发布组件隔离。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class SystemOperationAuditConsumer implements DataChangeConsumer {

	private final OperationAuditService operationAuditService;

	/**
	 * @param operationAuditService 独立事务审计持久化用例
	 */
	public SystemOperationAuditConsumer(OperationAuditService operationAuditService) {
		this.operationAuditService = operationAuditService;
	}

	@Override
	public void accept(DataChangeEvent change) {
		Object resource = change.after() == null ? change.before() : change.after();
		if (!(resource instanceof Auditable) || !supports(resource)) {
			return;
		}
		DataChangeMetadataDTO metadata = change.metadata();
		this.operationAuditService.recordOperation(new OperationAuditDTO(metadata.resourceType(), metadata.resourceId(),
				metadata.operation(), metadata.actor(), metadata.operation() + " " + metadata.resourceId(),
				snapshot(change.before(), metadata.details()), snapshot(change.after(), metadata.details()),
				metadata.targetIdentity(), metadata.resourceVersion()));
	}

	/**
	 * 只消费本模块明确支持的快照类型，不因未知对象实现标识而序列化其全部字段。
	 * @param resource 业务快照
	 * @return 本模块是否有白名单映射
	 */
	private boolean supports(Object resource) {
		return resource instanceof MenuModel || resource instanceof OperationTypeModel || resource instanceof RoleModel
				|| resource instanceof RoleDataScopeModel;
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
		if (resource instanceof MenuModel menu) {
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
		if (resource instanceof OperationTypeModel type) {
			return Map.of("id", type.id(), "code", type.code(), "name", type.name(), "description", type.description(),
					"builtin", type.builtin(), "enabled", type.enabled(), "sortOrder", type.sortOrder(), "version",
					type.version());
		}
		if (resource instanceof RoleModel role) {
			return Map.of("roleId", role.id(), "code", role.code(), "name", role.name(), "enabled", role.enabled(),
					"builtin", role.builtin(), "version", role.version(), "permissionCodes",
					details.getOrDefault("permissionCodes", java.util.List.of()));
		}
		if (resource instanceof RoleDataScopeModel model) {
			return Map.of("issuer", model.scope().issuer(), "mode", model.scope().mode().name(), "version",
					model.scope().version(), "userIds",
					model.targets().users().stream().map(user -> user.id()).toList(), "departmentIds",
					model.targets().departments().stream().map(department -> department.id()).toList());
		}
		throw new IllegalArgumentException("未声明资源审计白名单");
	}

}
