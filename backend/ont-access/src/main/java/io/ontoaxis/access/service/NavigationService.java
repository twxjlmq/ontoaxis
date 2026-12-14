package io.ontoaxis.access.service;

import java.util.List;

import io.ontoaxis.core.dto.NavigationItemDTO;

/**
 * 查询当前会话可见导航，接口与实际权限过滤实现分离。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface NavigationService {

	/**
	 * @return 当前主体可访问且祖先链有效的菜单节点
	 */
	List<NavigationItemDTO> findVisibleMenus();

}
