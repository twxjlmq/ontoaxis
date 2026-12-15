package io.ontoaxis.basic.service;

import java.util.Collections;
import java.util.List;

import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.dto.RoleDTO;

/**
 * 查询角色成员并执行独立的分配、撤销用例；保护最后管理员。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleMemberService {

	/**
	 * 执行成员清单查询用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 目标角色成员的外部身份显示列表
	 */
	List<IdentityDTO> findRoleMembers(String roleId);

	/**
	 * 在线核验身份平台用户并分配角色，无需事先登录，重复分配不重复写审计。
	 * @param roleId 角色稳定标识
	 * @param issuer 目标身份的可信签发者
	 * @param subject 目标身份的稳定主体
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色，不推进角色版本
	 */
	default RoleDTO assignRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata) {
		return assignRoleMembers(roleId, issuer, Collections.singletonList(subject), metadata);
	}

	/**
	 * 在线核验同一身份源中的全部用户，去重后原子分配。任一目标失败时不保留部分分配。
	 * @param roleId 角色稳定标识
	 * @param issuer 目标身份的可信签发者
	 * @param subjects 目标主体标识，每次 1 到 100 个
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色，不推进角色版本
	 */
	RoleDTO assignRoleMembers(String roleId, String issuer, List<String> subjects, WriteMetadataDTO metadata);

	/**
	 * 撤销已有角色成员，禁止撤销最后一位管理员。
	 * @param roleId 角色稳定标识
	 * @param issuer 目标身份的可信签发者
	 * @param subject 目标身份的稳定主体
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色，不推进角色版本
	 */
	RoleDTO revokeRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata);

}
