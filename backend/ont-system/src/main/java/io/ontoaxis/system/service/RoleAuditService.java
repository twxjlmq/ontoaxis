package io.ontoaxis.system.service;

import java.util.List;

import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.system.model.RoleModel;

/**
 * 为角色变更生成白名单快照并记录通用操作审计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleAuditService {

	/**
	 * 记录角色管理操作，删除使用变更前快照。
	 * @param actor 可信操作者
	 * @param operation 稳定角色操作类型
	 * @param role 目标角色及版本
	 * @param issuer 成员目标签发者，非成员操作可为空
	 * @param subject 成员目标主体，非成员操作可为空
	 * @param permissionCodes 本次采集的角色权限快照
	 */
	void recordRoleChange(AuthenticatedIdentity actor, String operation, RoleModel role, String issuer, String subject,
			List<String> permissionCodes);

	/**
	 * 读取角色及当前权限白名单，记录成功审计后返回相同角色快照。
	 * @param actor 已验证的操作者
	 * @param operation 稳定操作编码
	 * @param roleId 目标角色标识
	 * @param issuer 成员目标签发者，非成员操作为空
	 * @param subject 成员目标主体，非成员操作为空
	 * @return 已记录审计的当前角色快照
	 */
	RoleModel recordCurrentRoleChange(AuthenticatedIdentity actor, String operation, String roleId, String issuer,
			String subject);

	/**
	 * 记录首次角色关联，操作者与目标均为经过验证的登录身份。
	 * @param issuer 可信签发者
	 * @param subject 稳定主体
	 * @param role 目标角色
	 * @param permissionCodes 目标角色当前权限
	 */
	void recordInitialRoleAssignment(String issuer, String subject, RoleModel role, List<String> permissionCodes);

}
