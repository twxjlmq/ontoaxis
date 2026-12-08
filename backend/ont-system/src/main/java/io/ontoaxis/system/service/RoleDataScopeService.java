package io.ontoaxis.system.service;

import java.util.List;

import io.ontoaxis.platform.security.policy.DataScopeMode;
import io.ontoaxis.system.dto.RoleDataScopeDetailsDTO;
import io.ontoaxis.system.dto.WriteMetadataDTO;

/**
 * 查询及配置角色数据范围；目录核实在写事务之前执行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleDataScopeService {

	/**
	 * 查询角色范围。
	 * @param roleId 角色标识
	 * @return 范围、目标快照及可编辑状态
	 */
	RoleDataScopeDetailsDTO getRoleDataScope(String roleId);

	/**
	 * 保存角色范围。
	 * @param roleId 角色标识
	 * @param mode 范围模式
	 * @param userIds 自定义用户
	 * @param departmentIds 自定义部门
	 * @param version 预期范围版本
	 * @param issuer 数据范围所属身份源
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 更新后的范围
	 */
	RoleDataScopeDetailsDTO saveRoleDataScope(String roleId, DataScopeMode mode, List<String> userIds,
			List<String> departmentIds, long version, String issuer, WriteMetadataDTO metadata);

}
