package io.ontoaxis.system.service;

import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.model.RoleModel;

/**
 * 仅管理角色定义的查询、新增、修改和删除；登录准入与初始化仍由{@link RoleService}负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleManagementService {

	/**
	 * 执行角色分页查询用例。
	 * @param q 按编码或名称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param pageSize 每页数量，一至一百
	 * @return 匹配角色的分页结果，包含总数与当前页
	 */
	AccessPage<RoleModel> findRoles(String q, int page, int pageSize);

	/**
	 * 执行角色创建用例。
	 * @param code 可选稳定编码，缺省或空白时自动生成
	 * @param name 角色显示名称，不超过一百二十八字
	 * @param enabled 角色启用状态
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 新建角色的完整快照
	 */
	RoleModel createRole(String code, String name, boolean enabled, WriteMetadataDTO metadata);

	/**
	 * 执行角色更新用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param name 角色显示名称，不超过一百二十八字
	 * @param enabled 角色启用状态
	 * @param version 客户端读取的预期角色版本
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 更新后的角色快照
	 */
	RoleModel updateRole(String roleId, String name, boolean enabled, long version, WriteMetadataDTO metadata);

	/**
	 * 执行角色删除用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param metadata 服务端审计身份及目标版本前置条件
	 */
	void deleteRole(String roleId, WriteMetadataDTO metadata);

}
