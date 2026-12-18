package io.ontoaxis.basic.repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.basic.dto.RoleDataScopeSnapshotDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.core.dto.RoleDataScopeDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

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
	Optional<RoleDataScopeSnapshotDTO> findByRoleId(String roleId);

	/**
	 * 批量读取有效角色范围。没有授权的操作对应空列表，不与其他操作共享范围。
	 * @param identity 可信身份
	 * @param roleIds 已核验的有效角色标识
	 * @param permissionCodes 已声明的有效权限编码
	 * @return 按权限编码独立分组的角色范围
	 */
	Map<String, List<RoleDataScopeDTO>> findEffectiveScopes(AuthenticatedIdentity identity, Set<String> roleIds,
			Set<String> permissionCodes);

	/**
	 * @param scope 新配置
	 * @param targets 新目标
	 * @param version 预期版本
	 * @param metadata 可信来源
	 * @return 含持久化审计信息的最新快照
	 */
	RoleDataScopeSnapshotDTO saveConfiguration(RoleDataScopeDTO scope, RoleDataScopeTargetsDTO targets, long version,
			WriteMetadataDTO metadata);

}
