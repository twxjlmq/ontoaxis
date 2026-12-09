package io.ontoaxis.system.service;

import java.util.List;

import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.system.model.RoleModel;

/**
 * 发布完整角色变更事实，不决定审计或日志如何消费。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleChangeService {

	/**
	 * 发布角色管理变更，删除使用变更前快照。
	 * @param actor 可信操作者
	 * @param operation 稳定角色操作类型
	 * @param role 目标角色及版本
	 * @param issuer 成员目标签发者，非成员操作可为空
	 * @param subject 成员目标主体，非成员操作可为空
	 * @param permissionCodes 本次采集的角色权限快照
	 */
	void publishRoleChange(AuthenticatedIdentity actor, String operation, RoleModel role, String issuer, String subject,
			List<String> permissionCodes);

	/**
	 * 读取角色及当前关联事实，发布变更后返回相同业务快照。
	 * @param actor 已验证的操作者
	 * @param operation 稳定操作编码
	 * @param roleId 目标角色标识
	 * @param issuer 成员目标签发者，非成员操作为空
	 * @param subject 成员目标主体，非成员操作为空
	 * @return 当前角色快照
	 */
	RoleModel publishCurrentRoleChange(AuthenticatedIdentity actor, String operation, String roleId, String issuer,
			String subject);

	/**
	 * 发布首次角色关联，操作者与目标均为经过验证的登录身份。
	 * @param issuer 可信签发者
	 * @param subject 稳定主体
	 * @param role 目标角色
	 * @param permissionCodes 目标角色当前权限
	 */
	void publishInitialRoleAssignment(String issuer, String subject, RoleModel role, List<String> permissionCodes);

}
