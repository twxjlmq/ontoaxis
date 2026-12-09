package io.ontoaxis.system.model;

import java.util.List;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.platform.dto.MenuOperationBindingDTO;
import io.ontoaxis.platform.enums.MenuType;

/**
 * 映射 ont_menu 及其已加载操作关联的持久化聚合与编辑版本。
 *
 * @param id 菜单稳定标识
 * @param parentId 父目录标识，根节点为空
 * @param menuType 应用、目录或页面的明确类型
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
public record MenuModel(String id, String parentId, MenuType menuType, String name, String icon, int sortOrder,
		boolean enabled, String entryCode, int version, String routePath, String accessPermissionCode,
		List<MenuOperationBindingDTO> operations) implements Auditable {
	public MenuModel {
		operations = operations == null ? List.of() : List.copyOf(operations);
	}

	/** 兼容历史配置快照，缺少路由时访问层失败关闭。 */
	public MenuModel(String id, String parentId, MenuType menuType, String name, String icon, int sortOrder,
			boolean enabled, String entryCode, int version) {
		this(id, parentId, menuType, name, icon, sortOrder, enabled, entryCode, version, null, null, List.of());
	}
}
