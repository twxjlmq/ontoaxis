package io.ontoaxis.system.repository;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.platform.dto.RoleDataScopeDTO;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;

/**
 * 保存角色数据范围定义，并只读取确实授予指定操作的有效角色范围。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleDataScopeRepository {

	/**
	 * 查询独立角色范围快照。
	 * @param roleId 角色标识
	 * @return 缺省时为空
	 */
	Optional<RoleDataScopeDTO> findByRoleId(String roleId);

	/**
	 * 按预期版本创建或更新定义。
	 * @param scope 已验证快照
	 * @param expectedVersion 预期版本，零为首次配置
	 */
	void saveRoleDataScope(RoleDataScopeDTO scope, long expectedVersion);

	/**
	 * 查询该操作的有效角色范围。
	 * @param identity 可信身份
	 * @param permissionCode 已声明操作
	 * @return 有界角色范围
	 */
	List<RoleDataScopeDTO> findEffectiveScopes(AuthenticatedIdentity identity, String permissionCode);

}
