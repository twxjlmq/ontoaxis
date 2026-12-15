package io.ontoaxis.core.security.authorization;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.dto.MachineRoleDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 由角色拥有模块读取普通角色与应用授权，不允许内置角色。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface MachineRoleProvider {

	/**
	 * 查询包含可委派权限的启用普通角色。
	 * @param permissions 允许委派的外部权限
	 * @return 角色选择项
	 */
	List<MachineRoleDTO> findMachineRoles(Set<String> permissions);

	/**
	 * 按稳定角色重新计算机器权限和数据范围。
	 * @param identity 经核验的服务身份
	 * @param roleId 绑定角色标识
	 * @return 当前授权
	 */
	EffectiveAuthorizationDTO loadMachineAuthorization(AuthenticatedIdentity identity, String roleId);

}
