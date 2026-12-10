package io.ontoaxis.basic.repository;

import java.util.Optional;

import io.ontoaxis.core.repository.BaseRepository;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysRole;
import io.ontoaxis.basic.dto.RoleDTO;

/**
 * 保存角色定义、业务编码及并发版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleRepository extends BaseRepository<SysRole> {

	/**
	 * 按独立标识查询角色，不存在时拒绝。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 角色展示信息及当前聚合版本
	 */
	RoleDTO getRoleById(String roleId);

	/**
	 * 在调用方角色变更事务内读取并锁定目标角色行。
	 * @param roleId 角色稳定标识
	 * @return 已锁定的角色快照，不影响其他角色事务
	 */
	RoleDTO getRoleByIdForUpdate(String roleId);

	/**
	 * 按编码和名称分页查询角色及总数。
	 * @param q 编码或名称搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量
	 * @return 当前页角色及匹配总数
	 */
	AccessPage<RoleDTO> findRoles(String q, int page, int size);

	/**
	 * 新增普通角色并拒绝重复业务编码。
	 * @param code 唯一业务角色编码
	 * @param name 角色显示名称
	 * @param enabled 角色启用状态
	 * @return 新增角色及初始版本
	 */
	RoleDTO insertRole(String code, String name, boolean enabled, WriteMetadataDTO metadata);

	/**
	 * 按预期版本修改角色属性并递增版本。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param name 角色显示名称
	 * @param enabled 角色启用状态
	 * @param version 预期聚合版本
	 */
	void updateRole(String roleId, String name, boolean enabled, long version, WriteMetadataDTO metadata);

	/**
	 * 在权限变化后按预期版本递增聚合版本。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param version 预期聚合版本
	 */
	void incrementRoleVersion(String roleId, long version);

	/**
	 * 删除已由服务验证无成员且非内置的角色。
	 * @param roleId UUID格式的角色独立字符串标识
	 */
	void deleteRole(String roleId, WriteMetadataDTO metadata);

	/**
	 * 按唯一业务编码查询角色，缺失返回空。
	 * @param code 唯一业务角色编码
	 * @return 匹配角色，不存在时为空
	 */
	Optional<RoleDTO> findRoleByCode(String code);

}
