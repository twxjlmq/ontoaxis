package io.ontoaxis.system.service;

import java.util.List;

import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.model.IdentityModel;
import io.ontoaxis.system.model.RoleModel;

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
	List<IdentityModel> findRoleMembers(String roleId);

	/**
	 * 为角色分配可信的已登记身份，重复分配不重复写审计。
	 * @param roleId 角色稳定标识
	 * @param issuer 目标身份的可信签发者
	 * @param subject 目标身份的稳定主体
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色，不推进角色版本
	 */
	RoleModel assignRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata);

	/**
	 * 撤销已有角色成员，禁止撤销最后一位管理员。
	 * @param roleId 角色稳定标识
	 * @param issuer 目标身份的可信签发者
	 * @param subject 目标身份的稳定主体
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色，不推进角色版本
	 */
	RoleModel revokeRoleMember(String roleId, String issuer, String subject, WriteMetadataDTO metadata);

}
