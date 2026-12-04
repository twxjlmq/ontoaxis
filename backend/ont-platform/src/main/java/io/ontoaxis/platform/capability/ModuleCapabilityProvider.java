package io.ontoaxis.platform.capability;

import java.util.List;

/**
 * 由功能拥有模块提供可信权限和页面声明，装配层只负责汇总。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public interface ModuleCapabilityProvider {

	/**
	 * @return 本模块拥有的功能权限，不可重复声明其他模块编码
	 */
	List<PermissionDefinition> permissions();

	/**
	 * @return 本模块拥有的受控页面入口
	 */
	List<NavigationEntry> entries();

}
