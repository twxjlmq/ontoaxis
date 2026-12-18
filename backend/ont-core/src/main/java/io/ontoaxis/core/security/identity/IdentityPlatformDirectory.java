package io.ontoaxis.core.security.identity;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.pagination.AccessPage;

import org.springframework.data.domain.Slice;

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

	/**
	 * 搜索当前身份域用户或浏览所选部门及全部下级部门的成员。
	 * @param q 用户检索词，按部门浏览时须为空字符串
	 * @param departmentId 起始部门标识，空时按关键词检索
	 * @param page 页码，从1开始
	 * @param pageSize 每页数量，最多100
	 * @return 当前页及是否还有下一页
	 */
	Slice<DirectoryUser> findMemberCandidates(String q, String departmentId, int page, int pageSize);

	/** parentId空时返回所有顶级群组，否则返回该群组的直接子部门。 */
	List<DirectoryDepartment> findDepartments(String parentId);

	/** 获取实时用户，不存在抛404。 */
	DirectoryUser getUser(String userId);

	/** 获取当前身份域的部门，不存在抛404。 */
	DirectoryDepartment getDepartment(String departmentId);

	/**
	 * 读取身份平台的直属群组，供目录详情展示。
	 * @param userId 已验证用户标识
	 * @return 直属群组及其路径
	 */
	default List<DirectoryDepartment> findUserDepartments(String userId) {
		return findUserDepartmentIds(userId).stream().map(this::getDepartment).toList();
	}

	/** 返回所有直接群组，不自动含祖先。 */
	Set<String> findUserDepartmentIds(String userId);

	/**
	 * 完整读取指定部门的直属、启用的普通用户，不自动包含下级部门。
	 * @param departmentId 已核实的部门标识
	 * @return 当前身份域的用户 ID 集合，读取失败或超限时抛出异常
	 */
	Set<String> findDepartmentMemberIds(String departmentId);

	/** 有界展开起点及后代，循环或溢出拒绝。 */
	Set<String> findDepartmentAndDescendantIds(Set<String> departmentIds);

	/**
	 * 从身份平台的一页客户端中筛选独立服务客户端，只公开 Client ID。
	 * @param query 客户端标识搜索词
	 * @param page 原始目录页码，从 1 开始
	 * @param pageSize 原始目录每页条数
	 * @return 当前页候选及是否还有目录页
	 */
	default Slice<String> findMachineClients(String query, int page, int pageSize) {
		throw new io.ontoaxis.core.exception.BusinessException(503, "MACHINE_DIRECTORY_UNAVAILABLE", "未配置机器身份目录");
	}

	/**
	 * 读取独立机密客户端的服务账号，目录适配器未支持时拒绝接入。
	 * @param clientId 客户端公开标识
	 * @return 签发者内的稳定服务主体标识
	 */
	default String getServiceAccountSubject(String clientId) {
		throw new io.ontoaxis.core.exception.BusinessException(503, "MACHINE_DIRECTORY_UNAVAILABLE", "未配置机器身份目录");
	}

}
