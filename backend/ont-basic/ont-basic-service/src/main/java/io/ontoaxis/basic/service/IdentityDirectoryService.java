package io.ontoaxis.basic.service;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import java.util.List;

import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.IdentityMappingService;

/**
 * 提供外部身份显示目录查询及可信身份登记契约，不管理身份平台账号。
 * <p>
 * 登录登记回调继承自IdentityMappingService，登记不授予应用权限。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityDirectoryService extends IdentityMappingService {

	/**
	 * 实时查询当前身份源的用户，不使用本地展示缓存补充候选。
	 * @param q 用户名或姓名搜索词
	 * @param page 从1开始的页码
	 * @param size 每页数量
	 * @return 匹配身份的分页结果
	 */
	AccessPage<IdentityDTO> findIdentities(String q, int page, int size);

	/**
	 * 由管理员分配角色或切换访问状态时，登记目标身份并保留实际操作人。
	 * @param identity 已验证的目标身份
	 * @param actor 可信管理员身份
	 */
	void syncVerifiedIdentity(AuthenticatedIdentity identity, AuthenticatedIdentity actor);

	/**
	 * 为当前实时目录页补充本地记录信息，不创建未登记的身份。
	 * @param users 当前页用户
	 * @return 保留实时目录顺序的用户列表
	 */
	List<DirectoryUser> withLocalRecordTimes(List<DirectoryUser> users);

}
