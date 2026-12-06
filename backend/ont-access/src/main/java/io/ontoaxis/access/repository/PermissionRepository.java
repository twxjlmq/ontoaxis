package io.ontoaxis.access.repository;

import java.util.List;

import io.ontoaxis.platform.capability.PermissionDefinition;

/**
 * 管理可信权限定义及其启停状态。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface PermissionRepository {

	/**
	 * 筛选候选集合中仍启用的权限编码。
	 * @param codes 待筛选权限编码
	 * @return 候选集合中启用的权限编码
	 */
	List<String> findEnabledPermissionCodes(List<String> codes);

	/**
	 * 同步可信权限定义名称并保留原有启停状态。
	 * @param definitions 可信模块声明的权限元数据
	 */
	void synchronizePermissionDefinitions(List<PermissionDefinition> definitions);

}
