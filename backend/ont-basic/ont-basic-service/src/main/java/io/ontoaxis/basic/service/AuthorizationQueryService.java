package io.ontoaxis.basic.service;

import java.util.Set;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.PermissionResourceDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 查询角色事实和主体授权配置，不判断调用者是否可以执行业务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationQueryService extends io.ontoaxis.core.security.authorization.MachineRoleProvider {

	/**
	 * 读取角色、权限与数据范围的统一授权快照。
	 * @param identity 当前已验证身份
	 * @param groupIds 本次请求从目录读取的直属群组
	 * @return 当前授权快照
	 */
	EffectiveAuthorizationDTO loadAuthorization(AuthenticatedIdentity identity, Set<String> groupIds);

	/**
	 * @param resourceId 角色主键
	 * @return 当前角色版本、内置状态和有效权限绑定
	 */
	PermissionResourceDTO getRoleResource(String resourceId);

}
