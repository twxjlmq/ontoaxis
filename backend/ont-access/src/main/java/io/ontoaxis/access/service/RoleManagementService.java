package io.ontoaxis.access.service;

/**
 * 仅管理角色定义的查询、新增、修改和删除；登录准入与初始化仍由{@link RoleService}负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RoleManagementService {

	/** 管理系统角色及其授权所需的稳定权限编码。 */
	String MANAGE_PERMISSION = "system:authorization:manage";

	/**
	 * 执行角色分页查询用例。
	 * @param q 按编码或名称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param pageSize 每页数量，一至一百
	 * @return 匹配角色的分页结果，包含总数与当前页
	 */
	AccessPage<RoleView> findRoles(String q, int page, int pageSize);

	/**
	 * 执行角色创建用例。
	 * @param code 新角色的稳定编码
	 * @param name 角色显示名称，不超过一百二十八字
	 * @param enabled 角色启用状态
	 * @return 新建角色的完整快照
	 */
	RoleView createRole(String code, String name, boolean enabled);

	/**
	 * 执行角色更新用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param name 角色显示名称，不超过一百二十八字
	 * @param enabled 角色启用状态
	 * @param version 客户端读取的预期角色版本
	 * @return 更新后的角色快照
	 */
	RoleView updateRole(String roleId, String name, boolean enabled, long version);

	/**
	 * 执行角色删除用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 */
	void deleteRole(String roleId);

}
