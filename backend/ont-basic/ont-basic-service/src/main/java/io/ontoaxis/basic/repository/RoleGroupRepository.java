package io.ontoaxis.basic.repository;

import java.util.List;

import io.ontoaxis.basic.entity.SysRoleGroup;
import io.ontoaxis.core.repository.BaseRepository;

/**
 * 查询和保存角色群组映射。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleGroupRepository extends BaseRepository<SysRoleGroup> {

	/**
	 * 查询指定角色的绑定。
	 * @param roleId 角色标识
	 * @return 绑定列表
	 */
	List<SysRoleGroup> findByRoleIdOrderByGroupPathAsc(String roleId);

	/**
	 * 没有映射时跳过远程成员查询。
	 * @param issuer 可信签发者
	 * @return 是否存在映射
	 */
	boolean existsByIssuer(String issuer);

}
