package io.ontoaxis.access.repository;

import io.ontoaxis.access.service.AccessPage;
import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;

/**
 * 管理经过验证的最小身份映射。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityMappingRepository {

	/**
	 * 分页查询最小可信身份目录及总数。
	 * @param q 编码或名称搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量
	 * @return 当前页最小身份映射及匹配总数
	 */
	AccessPage<IdentityView> findIdentities(String q, int page, int size);

	/**
	 * 查询可信身份引用是否已登记。
	 * @param issuer 可信签发者
	 * @param subject 签发者内稳定主体标识
	 * @return 身份引用是否已登记
	 */
	boolean existsIdentity(String issuer, String subject);

	/**
	 * 保存经过验证的身份引用及最近用户名。
	 * @param identity 已验证的最小身份信息
	 */
	void saveIdentityMapping(AuthenticatedIdentity identity);

}
