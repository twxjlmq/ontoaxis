package io.ontoaxis.system.vo;

import java.util.List;

import io.ontoaxis.platform.dto.MenuOperationBindingDTO;
import io.ontoaxis.platform.enums.MenuType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 角色授权目录中的菜单及其已注册操作权限，不表示当前用户的过滤导航。
 *
 * @param id 菜单标识
 * @param parentId 父节点
 * @param name 显示名称
 * @param menuType 应用、目录或页面的明确类型
 * @param icon 图标
 * @param entryCode 已注册入口
 * @param requiredPermissions 入口依赖的同一组功能权限，目录为空
 * @param routePath 站内绝对路由，目录或待重配旧页面为空
 * @param accessPermissionCode 页面读取权限，目录为空
 * @param operations 当前菜单操作绑定
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "角色授权目录中的菜单及其已注册操作权限，不表示当前用户的过滤导航。")
public record AuthorizationMenuVO(@Schema(description = "菜单标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "父节点", requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String parentId,
		@Schema(description = "显示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "目录或页面", requiredMode = Schema.RequiredMode.REQUIRED) MenuType menuType,
		@Schema(description = "图标", requiredMode = Schema.RequiredMode.REQUIRED) String icon,
		@Schema(description = "已注册入口", requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String entryCode,
		@Schema(description = "入口依赖的同一组功能权限，目录为空",
				requiredMode = Schema.RequiredMode.REQUIRED) List<String> requiredPermissions,
		@Schema(description = "站内绝对路由，目录或待重配旧页面为空", requiredMode = Schema.RequiredMode.REQUIRED,
				nullable = true) String routePath,
		@Schema(description = "页面读取权限，目录为空", requiredMode = Schema.RequiredMode.REQUIRED,
				nullable = true) String accessPermissionCode,
		@Schema(description = "当前菜单操作绑定",
				requiredMode = Schema.RequiredMode.REQUIRED) List<MenuOperationBindingDTO> operations) {
	public AuthorizationMenuVO {
		requiredPermissions = List.copyOf(requiredPermissions);
		operations = List.copyOf(operations);
	}

	/** 兼容旧调用方，只读缺省路由配置。 */
	public AuthorizationMenuVO(String id, String parentId, String name, MenuType menuType, String icon,
			String entryCode, List<String> requiredPermissions) {
		this(id, parentId, name, menuType, icon, entryCode, requiredPermissions, null, null, List.of());
	}
}
