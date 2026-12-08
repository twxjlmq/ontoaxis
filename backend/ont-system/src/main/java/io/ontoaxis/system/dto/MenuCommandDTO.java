package io.ontoaxis.system.dto;

import java.util.List;

import io.ontoaxis.platform.enums.MenuType;

/**
 * 菜单创建或完整替换所需的配置。
 *
 * @param parentId 父目录标识，根节点为空
 * @param menuType APPLICATION应用、DIRECTORY目录、PAGE页面；按钮在operations中配置
 * @param name 不超过八十字的显示名称
 * @param icon 受支持的图标编码
 * @param sortOrder 同级排序值
 * @param enabled 是否启用导航展示
 * @param entryCode 已废弃的保留入口编码，不作为路由或授权来源
 * @param version 修改时的预期版本，创建可为空
 * @param routePath 站内绝对路由，目录或待重配旧页面为空
 * @param accessPermissionCode 页面读取权限，目录为空
 * @param operations 当前菜单操作绑定
 * @author 乌草坡
 * @since 0.1.0
 */
public record MenuCommandDTO(String parentId, MenuType menuType, String name, String icon, Integer sortOrder,
		Boolean enabled, String entryCode, Integer version, String routePath, String accessPermissionCode,
		List<MenuOperationDTO> operations) {
	public MenuCommandDTO {
		operations = operations == null ? List.of() : List.copyOf(operations);
	}

	/** 兼容旧Java调用方，页面命令仍需在服务端提供合法路由。 */
	public MenuCommandDTO(String parentId, MenuType menuType, String name, String icon, Integer sortOrder,
			Boolean enabled, String entryCode, Integer version) {
		this(parentId, menuType, name, icon, sortOrder, enabled, entryCode, version, null, null, List.of());
	}
}
