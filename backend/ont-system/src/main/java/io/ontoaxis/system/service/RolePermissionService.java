package io.ontoaxis.system.service;

import java.util.List;

import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.model.RoleModel;

/**
 * 管理角色权限查询、幂等增量变更及带版本的显式整批替换。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RolePermissionService {

	/**
	 * 执行权限目录查询用例。
	 * @return 代码注册的可信权限定义列表
	 */
	List<PermissionDefinition> findPermissions();

	/**
	 * 查询目标角色已配置的权限。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 目标角色配置的权限编码列表
	 */
	List<String> findRolePermissions(String roleId);

	/**
	 * 执行角色权限替换用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param permissionCodes 需要完整替换的权限编码集合
	 * @param version 客户端读取的预期角色版本
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 替换完成后的角色及最新版本
	 */
	RoleModel replaceRolePermissions(String roleId, List<String> permissionCodes, long version,
			WriteMetadataDTO metadata);

	/**
	 * 增量新增权限，不重复推进版本或审计。
	 * @param roleId 角色标识
	 * @param permissionCodes 新增编码
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色
	 */
	RoleModel grantRolePermissions(String roleId, List<String> permissionCodes, WriteMetadataDTO metadata);

	/**
	 * 增量撤销权限，不影响其他权限关联。
	 * @param roleId 角色标识
	 * @param permissionCodes 撤销编码
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色
	 */
	RoleModel revokeRolePermissions(String roleId, List<String> permissionCodes, WriteMetadataDTO metadata);

	/**
	 * 原子应用授权差量，不需要客户端聚合版本。
	 * @param roleId 角色独立标识
	 * @param grantedPermissionCodes 新增编码
	 * @param revokedPermissionCodes 撤销编码
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 最新角色和版本
	 */
	RoleModel changeRolePermissions(String roleId, List<String> grantedPermissionCodes,
			List<String> revokedPermissionCodes, WriteMetadataDTO metadata);

}
