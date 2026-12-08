package io.ontoaxis.system.vo;

import java.util.List;

import io.ontoaxis.platform.dto.MenuOperationBindingDTO;
import io.ontoaxis.platform.enums.MenuType;
import io.ontoaxis.system.model.MenuModel;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 菜单展示配置与编辑版本。
 *
 * @param id 菜单稳定标识
 * @param parentId 父目录标识，根节点为空
 * @param menuType 菜单明确类型：应用、目录或页面
 * @param name 显示名称
 * @param icon 受支持的图标编码
 * @param sortOrder 同级排序值
 * @param enabled 是否显示导航，不作为授权开关
 * @param entryCode 已废弃的保留入口编码，不作为路由或授权来源
 * @param version 菜单编辑版本
 * @param routePath 站内绝对路由，目录或待重配旧页面为空
 * @param accessPermissionCode 页面读取权限，目录为空
 * @param operations 当前菜单操作绑定
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "菜单展示配置与编辑版本。")
public record MenuVO(@Schema(description = "菜单稳定标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "父目录标识，根节点为空", requiredMode = Schema.RequiredMode.REQUIRED,
				nullable = true) String parentId,
		@Schema(description = "菜单明确类型：应用、目录或页面", requiredMode = Schema.RequiredMode.REQUIRED) MenuType menuType,
		@Schema(description = "显示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "受支持的图标编码", requiredMode = Schema.RequiredMode.REQUIRED) String icon,
		@Schema(description = "同级排序值", requiredMode = Schema.RequiredMode.REQUIRED) int sortOrder,
		@Schema(description = "是否显示导航，不作为授权开关", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "已废弃的保留入口编码，不作为路由或授权来源", requiredMode = Schema.RequiredMode.REQUIRED,
				nullable = true) String entryCode,
		@Schema(description = "菜单编辑版本", requiredMode = Schema.RequiredMode.REQUIRED) int version,
		@Schema(description = "站内绝对路由，目录或待重配旧页面为空", requiredMode = Schema.RequiredMode.REQUIRED,
				nullable = true) String routePath,
		@Schema(description = "页面读取权限，目录为空", requiredMode = Schema.RequiredMode.REQUIRED,
				nullable = true) String accessPermissionCode,
		@Schema(description = "当前菜单操作绑定",
				requiredMode = Schema.RequiredMode.REQUIRED) List<MenuOperationBindingDTO> operations) {
	public MenuVO {
		operations = operations == null ? List.of() : List.copyOf(operations);
	}

	/**
	 * 兼容历史配置快照，缺少路由时访问层失败关闭。
	 */
	public MenuVO(String id, String parentId, MenuType menuType, String name, String icon, int sortOrder,
			boolean enabled, String entryCode, int version) {
		this(id, parentId, menuType, name, icon, sortOrder, enabled, entryCode, version, null, null, List.of());
	}

	/**
	 * 从持久化模型提取接口展示字段。
	 * @param model 已读取的业务数据
	 * @return 不暴露持久化类型的接口视图
	 */
	public static MenuVO fromModel(MenuModel model) {
		return new MenuVO(model.id(), model.parentId(), model.menuType(), model.name(), model.icon(), model.sortOrder(),
				model.enabled(), model.entryCode(), model.version(), model.routePath(), model.accessPermissionCode(),
				model.operations());
	}
}
