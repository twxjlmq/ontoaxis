package io.ontoaxis.basic.service;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.PermissionResourceDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 查询角色事实和主体授权配置，不判断调用者是否可以执行业务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationQueryService {

	/**
	 * @param resourceId 角色主键
	 * @return 当前角色版本、内置状态和有效权限绑定
	 */
	PermissionResourceDTO getRoleResource(String resourceId);

	/**
	 * @param identity 已验证的稳定身份
	 * @return 当前配置的角色、操作权限及数据范围快照
	 */
	EffectiveAuthorizationDTO loadAuthorization(AuthenticatedIdentity identity);

}
