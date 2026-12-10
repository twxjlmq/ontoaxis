package io.ontoaxis.basic.service;

import java.util.List;

import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.pagination.AccessPage;

/**
 * 定义受角色管理权限保护的真实身份平台候选查询。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityPlatformManagementService {

	/**
	 * 查询真实用户候选。
	 * @param q 搜索词，最多128字符
	 * @param page 从1开始的页码，最多10000
	 * @param pageSize 每页最多100
	 * @return 用户及总数
	 */
	AccessPage<DirectoryUser> findUsers(String q, int page, int pageSize);

	/**
	 * 懒加载根内部门。
	 * @param parentId 可空父部门ID，空时返回根
	 * @return 直接子部门，最多500个
	 */
	List<DirectoryDepartment> findDepartments(String parentId);

}
