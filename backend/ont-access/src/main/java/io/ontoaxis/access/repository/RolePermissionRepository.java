package io.ontoaxis.access.repository;

import java.util.List;
import java.util.Set;

import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;

/**
 * 保存角色权限关联并查询有效权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RolePermissionRepository {

	/**
	 * 通过有效角色及启用权限关联查询身份权限。
	 * @param identity 已验证的最小身份信息
	 * @return 身份当前有效权限编码集合
	 */
	Set<String> findEffectivePermissionCodes(AuthenticatedIdentity identity);

	/**
	 * 查询指定角色当前关联的权限编码。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 角色关联的全部权限编码
	 */
	List<String> findRolePermissionCodes(String roleId);

	/**
	 * 完整替换角色权限关联，仅供显式替换用例调用。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param permissions 需要变更的权限编码集合
	 */
	void replaceRolePermissions(String roleId, Set<String> permissions);

	/**
	 * 按编码批量新增权限关联，重复关联忽略。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param permissions 需要变更的权限编码集合
	 */
	void grantPermissions(String roleId, Set<String> permissions);

	/**
	 * 按编码集合定向撤销关联，保留其他关联。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param permissions 需要变更的权限编码集合
	 */
	void revokePermissions(String roleId, Set<String> permissions);

}
