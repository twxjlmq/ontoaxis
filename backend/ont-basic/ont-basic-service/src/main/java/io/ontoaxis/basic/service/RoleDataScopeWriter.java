package io.ontoaxis.basic.service;

import io.ontoaxis.basic.dto.RoleDataScopeSnapshotDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.security.policy.DataScopeMode;

/**
 * 在独立受保护事务内保存已核实的数据范围及统一操作审计。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleDataScopeWriter {

	/**
	 * 持久化范围。
	 * @param roleId 角色标识
	 * @param issuer 可信签发者
	 * @param mode 范围
	 * @param targets 核实过的有界目标
	 * @param version 预期版本
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 提交快照
	 */
	RoleDataScopeSnapshotDTO save(String roleId, String issuer, DataScopeMode mode, RoleDataScopeTargetsDTO targets,
			long version, WriteMetadataDTO metadata);

}
