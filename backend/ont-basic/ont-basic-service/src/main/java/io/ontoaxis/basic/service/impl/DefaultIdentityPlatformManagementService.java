package io.ontoaxis.basic.service.impl;

import java.util.List;

import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.basic.service.IdentityPlatformManagementService;

/**
 * 以角色管理权限保护身份平台候选查询；出站目录本身供业务范围解析使用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@org.springframework.stereotype.Service
public class DefaultIdentityPlatformManagementService implements IdentityPlatformManagementService {

	private final IdentityPlatformDirectory identityPlatformDirectory;

	/**
	 * 创建身份目录管理能力。
	 * @param identityPlatformDirectory 真实只读身份目录
	 */
	public DefaultIdentityPlatformManagementService(IdentityPlatformDirectory identityPlatformDirectory) {
		this.identityPlatformDirectory = identityPlatformDirectory;
	}

	/**
	 * 查询真实用户候选。
	 * @param q 搜索词
	 * @param page 从1开始的页码
	 * @param pageSize 每页最多100
	 * @return 用户及总数
	 */
	@Override
	public AccessPage<DirectoryUser> findUsers(String q, int page, int pageSize) {
		return this.identityPlatformDirectory.findUsers(q, page, pageSize);
	}

	/**
	 * 懒加载根内部门。
	 * @param parentId 可空父部门ID，空时返回根
	 * @return 直接子部门
	 */
	@Override
	public List<DirectoryDepartment> findDepartments(String parentId) {
		return this.identityPlatformDirectory.findDepartments(parentId);
	}

}
