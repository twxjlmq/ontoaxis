package io.ontoaxis.basic.event;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.dto.MenuDTO;
import io.ontoaxis.basic.dto.OperationTypeDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.RoleDataScopeSnapshotDTO;
import io.ontoaxis.basic.dto.RoleGroupDTO;
import io.ontoaxis.basic.entity.SysDictionary;
import io.ontoaxis.basic.entity.SysIdentity;
import io.ontoaxis.basic.entity.SysMenu;
import io.ontoaxis.basic.entity.SysOperationType;
import io.ontoaxis.basic.entity.SysParameter;
import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.entity.SysRoleDataScope;
import io.ontoaxis.basic.entity.SysRoleGroup;
import io.ontoaxis.basic.entity.SysRolePermission;
import io.ontoaxis.basic.entity.SysSubjectRole;
import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.ApplicationEventPublisher;

/**
 * 将可信业务快照转换成允许记录的审计数据，通过 Spring 交给提交后监听器。
 *
 * @author 乌草坡
 * @since 0.4.0
 */
public final class SystemAuditEvents {

	private static final Logger logger = LoggerFactory.getLogger(SystemAuditEvents.class);

	private SystemAuditEvents() {
	}

	/**
	 * @param events Spring 事件发布器
	 * @param entityType 来源实体类型，用于核对审计标记
	 * @param before 变更前业务快照
	 * @param after 变更后业务快照
	 * @param metadata 可信操作者及业务操作
	 */
	public static void publish(ApplicationEventPublisher events, Class<?> entityType, Object before, Object after,
			DataChangeMetadataDTO metadata) {
		if (!Auditable.class.isAssignableFrom(entityType) || (before == null && after == null)
				|| (before != null && !supports(entityType, before)) || (after != null && !supports(entityType, after))
				|| metadata.actor() == null) {
			return;
		}
		try {
			events.publishEvent(new ChangeAuditLogDTO(metadata.resourceType(), metadata.resourceId(),
					metadata.operation(), metadata.actor(), metadata.operation() + " " + metadata.resourceId(),
					snapshot(before, previousDetails(metadata)), snapshot(after, metadata.details()),
					metadata.targetIdentity(), metadata.resourceVersion()));
		}
		catch (RuntimeException exception) {
			logger.warn("系统审计数据发布失败，分类={}", exception.getClass().getSimpleName());
		}
	}

	/**
	 * @param metadata 已冻结的前后权限事实
	 * @return 变更前对应的白名单补充信息
	 */
	private static Map<String, Object> previousDetails(DataChangeMetadataDTO metadata) {
		if (!metadata.details().containsKey("previousPermissionCodes"))
			return metadata.details();
		Map<String, Object> details = new LinkedHashMap<>(metadata.details());
		details.put("permissionCodes", metadata.details().get("previousPermissionCodes"));
		return Map.copyOf(details);
	}

	/**
	 * 只消费本模块明确支持的快照类型，不因未知对象实现标识而序列化其全部字段。
	 * @param entityType 来源实体
	 * @param resource 业务快照
	 * @return 本模块是否有白名单映射
	 */
	private static boolean supports(Class<?> entityType, Object resource) {
		return entityType == SysRoleGroup.class && resource instanceof RoleGroupDTO
				|| entityType == SysIdentity.class && resource instanceof Boolean
				|| entityType == SysMenu.class && resource instanceof MenuDTO
				|| entityType == SysOperationType.class && resource instanceof OperationTypeDTO
				|| (entityType == SysRole.class || entityType == SysSubjectRole.class
						|| entityType == SysRolePermission.class) && resource instanceof RoleDTO
				|| entityType == SysRoleDataScope.class && resource instanceof RoleDataScopeSnapshotDTO
				|| entityType == SysDictionary.class && resource instanceof DictionaryDTO
				|| entityType == SysParameter.class && resource instanceof Integer;
	}

	/**
	 * 选择当前资源类型允许记录的字段，删除保留原值，新增不伪造历史值。
	 * @param resource 不可变业务快照
	 * @param details 仅选取角色权限编码或参数编码
	 * @return 可序列化白名单对象，缺少快照时为空
	 */
	private static Map<String, Object> snapshot(Object resource, Map<String, Object> details) {
		if (resource == null) {
			return null;
		}
		if (resource instanceof Boolean suspended)
			return Map.of("suspended", suspended);
		if (resource instanceof RoleGroupDTO group)
			return Map.of("roleId", group.roleId(), "groupId", group.groupId(), "issuer", group.issuer(), "path",
					group.path());
		if (resource instanceof Integer value && details.get("parameterCode") instanceof String code) {
			return Map.of("code", code, "value", value);
		}
		if (resource instanceof DictionaryDTO dictionary) {
			Map<String, Object> state = new LinkedHashMap<>();
			state.put("id", dictionary.id());
			state.put("parentId", dictionary.parentId());
			state.put("name", dictionary.name());
			state.put("code", dictionary.code());
			state.put("enabled", dictionary.enabled());
			state.put("sortOrder", dictionary.sortOrder());
			state.put("remark", dictionary.remark());
			return state;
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
			state.put("routePath", menu.routePath());
			state.put("accessPermissionCode", menu.accessPermissionCode());
			state.put("operations", menu.operations());
			return state;
		}
		if (resource instanceof OperationTypeDTO type) {
			return Map.of("id", type.id(), "code", type.code(), "name", type.name(), "description", type.description(),
					"builtin", type.builtin(), "enabled", type.enabled(), "sortOrder", type.sortOrder());
		}
		if (resource instanceof RoleDTO role) {
			return Map.of("roleId", role.id(), "code", role.code(), "name", role.name(), "enabled", role.enabled(),
					"builtin", role.builtin(), "version", role.version(), "permissionCodes",
					details.getOrDefault("permissionCodes", List.of()));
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
