package io.ontoaxis.basic.service;

import java.util.List;

import io.ontoaxis.basic.dto.RoleGroupDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.core.security.identity.DirectoryDepartment;

/**
 * 角色与身份平台直属群组映射。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleGroupService {

	/**
	 * 读取绑定并刷新群组展示路径。
	 * @param roleId 角色标识
	 * @return 群组列表
	 */
	List<RoleGroupDTO> findGroups(String roleId);

	/**
	 * 绑定普通角色与群组，重复绑定幂等。
	 * @param roleId 角色标识
	 * @param issuer 签发者
	 * @param group 已验证群组
	 * @param metadata 可信操作人及目标版本
	 */
	void bind(String roleId, String issuer, DirectoryDepartment group, WriteMetadataDTO metadata);

	/**
	 * 解除群组绑定。
	 * @param roleId 角色标识
	 * @param id 绑定标识
	 * @param metadata 可信操作人及目标版本
	 */
	void unbind(String roleId, String id, WriteMetadataDTO metadata);

}
