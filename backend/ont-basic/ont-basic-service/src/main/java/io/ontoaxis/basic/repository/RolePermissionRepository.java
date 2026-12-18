package io.ontoaxis.basic.repository;

import java.util.List;
import java.util.Set;

import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.core.dto.MachineRoleDTO;

/**
 * 保存角色权限关联并查询有效权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RolePermissionRepository {

	/**
	 * 通过有效角色及启用权限关联查询身份权限。
	 * @param roleIds 已核验的有效角色标识
	 * @return 身份当前有效权限编码集合
	 */
	Set<String> findEffectivePermissionCodes(Set<String> roleIds);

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

	/**
	 * 保存实际权限差量与聚合版本，成功后由仓储统一通知。
	 * @param before 已锁定的角色及其版本
	 * @param previousCodes 变更前的权限编码，用于审计
	 * @param granted 实际新增权限
	 * @param revoked 实际撤销权限
	 * @param metadata 可信写入来源
	 * @return 最新角色
	 */
	RoleDTO changePermissions(RoleDTO before, List<String> previousCodes, Set<String> granted, Set<String> revoked,
			WriteMetadataDTO metadata);

	/**
	 * 保存完整权限配置与预期版本，不将通知交给服务处理。
	 * @param before 已锁定的角色及其版本
	 * @param codes 完整权限集合
	 * @param metadata 可信写入来源
	 * @return 最新角色
	 */
	RoleDTO replacePermissionConfiguration(RoleDTO before, Set<String> codes, WriteMetadataDTO metadata);

	/**
	 * 批量读取普通角色与启用的权限，供应用绑定使用。
	 * @param permissions 外部接口支持的权限编码
	 * @return 按角色聚合的当前权限
	 */
	List<MachineRoleDTO> findMachineRoles(Set<String> permissions);

}
