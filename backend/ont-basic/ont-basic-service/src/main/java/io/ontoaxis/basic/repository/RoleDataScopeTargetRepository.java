package io.ontoaxis.basic.repository;

import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;

/**
 * 仅持久化角色自定义范围的目标快照，由范围定义版本共同保护。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleDataScopeTargetRepository {

	/**
	 * 查询角色目标。
	 * @param roleId 角色标识
	 * @return 自定义目标快照
	 */
	RoleDataScopeTargetsDTO findTargets(String roleId);

	/**
	 * 在已有写事务中替换目标。
	 * @param roleId 角色标识
	 * @param targets 已核实且有界的目标
	 * @param metadata 可信操作来源
	 */
	void replaceTargets(String roleId, RoleDataScopeTargetsDTO targets, WriteMetadataDTO metadata);

}
