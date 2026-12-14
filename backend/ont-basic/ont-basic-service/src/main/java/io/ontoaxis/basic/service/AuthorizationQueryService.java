package io.ontoaxis.basic.service;

import io.ontoaxis.core.dto.PermissionResourceDTO;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;

/**
 * 查询角色事实和主体授权配置，不判断调用者是否可以执行业务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationQueryService extends AuthorizationDataProvider {

	/**
	 * @param resourceId 角色主键
	 * @return 当前角色版本、内置状态和有效权限绑定
	 */
	PermissionResourceDTO getRoleResource(String resourceId);

}
