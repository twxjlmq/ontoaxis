package io.ontoaxis.platform.dto;

import java.util.List;

import io.ontoaxis.platform.enums.MenuType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 表示执行层所需的只读导航配置投影。
 *
 * @param id 稳定菜单标识
 * @param parentId 父目录，根为空
 * @param menuType 应用、目录或页面的明确类型
 * @param name 展示名称
 * @param icon 图标
 * @param sortOrder 同级排序值
 * @param enabled 导航启用状态
 * @param entryCode 受控入口编码，目录为空
 * @param version 配置版本
 * @param routePath 站内绝对路由，目录或待重配旧页面为空
 * @param accessPermissionCode 页面读取权限，目录为空
 * @param operations 当前菜单操作绑定
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "表示执行层所需的只读导航配置投影。")
public record NavigationItemDTO(@Schema(description = "稳定菜单标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "父目录，根为空", requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String parentId,
		@Schema(description = "目录或页面", requiredMode = Schema.RequiredMode.REQUIRED) MenuType menuType,
		@Schema(description = "展示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "图标", requiredMode = Schema.RequiredMode.REQUIRED) String icon,
		@Schema(description = "同级排序值", requiredMode = Schema.RequiredMode.REQUIRED) int sortOrder,
		@Schema(description = "导航启用状态", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "受控入口编码，目录为空", requiredMode = Schema.RequiredMode.REQUIRED,
				nullable = true) String entryCode,
		@Schema(description = "配置版本", requiredMode = Schema.RequiredMode.REQUIRED) int version,
		@Schema(description = "站内绝对路由，目录或待重配旧页面为空", requiredMode = Schema.RequiredMode.REQUIRED,
				nullable = true) String routePath,
		@Schema(description = "页面读取权限，目录为空", requiredMode = Schema.RequiredMode.REQUIRED,
				nullable = true) String accessPermissionCode,
		@Schema(description = "当前菜单操作绑定",
				requiredMode = Schema.RequiredMode.REQUIRED) List<MenuOperationBindingDTO> operations) {
	public NavigationItemDTO {
		operations = operations == null ? List.of() : List.copyOf(operations);
	}

	/** 保留旧只读投影构造，缺路由及权限时不授予页面访问。 */
	public NavigationItemDTO(String id, String parentId, MenuType menuType, String name, String icon, int sortOrder,
			boolean enabled, String entryCode, int version) {
		this(id, parentId, menuType, name, icon, sortOrder, enabled, entryCode, version, null, null, List.of());
	}
}
