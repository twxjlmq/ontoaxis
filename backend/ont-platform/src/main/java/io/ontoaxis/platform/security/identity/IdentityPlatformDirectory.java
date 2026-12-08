package io.ontoaxis.platform.security.identity;

import io.ontoaxis.platform.web.AccessPage;

import java.util.List;
import java.util.Set;

/**
 * 真实身份平台只读目录，不可用时拒绝且无本地兜底。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityPlatformDirectory {

	/**
	 * @return 可信身份源签发者
	 */
	String issuer();

	/** 查询有界用户页，page从1开始，pageSize最多100。 */
	AccessPage<DirectoryUser> findUsers(String q, int page, int pageSize);

	/** parentId空时返回根，否则最多返回500个直接子部门。 */
	List<DirectoryDepartment> findDepartments(String parentId);

	/** 获取实时用户，不存在抛404。 */
	DirectoryUser getUser(String userId);

	/** 获取根内部门，不存在或根外抛404。 */
	DirectoryDepartment getDepartment(String departmentId);

	/** 返回根内直接群组，不自动含祖先。 */
	Set<String> findUserDepartmentIds(String userId);

	/** 有界展开起点及后代，循环或溢出拒绝。 */
	Set<String> findDepartmentAndDescendantIds(Set<String> departmentIds);

}
