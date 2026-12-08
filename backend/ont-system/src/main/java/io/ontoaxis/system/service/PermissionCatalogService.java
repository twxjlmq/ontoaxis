package io.ontoaxis.system.service;

import java.util.List;

import io.ontoaxis.platform.capability.PermissionDefinition;

/**
 * 提供Controller权限目录及受控启动同步契约，不承担用户请求鉴权。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface PermissionCatalogService {

	/**
	 * @return 实际装配Controller声明的可信权限定义，未装配目录时为空
	 */
	List<PermissionDefinition> findDefinitions();

	/** 在启动业务事务内同步定义及内置管理员已启用权限，不覆盖普通角色授权。 */
	void synchronizeCapabilities();

}
