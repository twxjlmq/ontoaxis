package io.ontoaxis.basic.dto;

import java.util.List;

import io.ontoaxis.core.dto.MenuOperationBindingDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.enums.MenuType;

/**
 * 映射 sys_menu 及其已加载操作关联的持久化聚合。
 *
 * @param id 菜单稳定标识
 * @param parentId 父目录标识，根节点为空
 * @param menuType 应用、目录或页面的明确类型
 * @param name 显示名称
 * @param icon 受支持的图标编码
 * @param sortOrder 同级排序值
 * @param enabled 是否显示导航，不作为授权开关
 * @param routePath 站内绝对路由，应用和目录为空
 * @param accessPermissionCode 页面读取权限，目录为空
 * @param operations 当前菜单操作绑定
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record MenuDTO(String id, String parentId, MenuType menuType, String name, String icon, int sortOrder,
		boolean enabled, String routePath, String accessPermissionCode, List<MenuOperationBindingDTO> operations,
		RecordAuditDTO audit) {
	public MenuDTO {
		operations = operations == null ? List.of() : List.copyOf(operations);
	}

}
