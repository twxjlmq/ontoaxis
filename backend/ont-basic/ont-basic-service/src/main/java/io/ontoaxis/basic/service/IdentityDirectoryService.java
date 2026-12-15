package io.ontoaxis.basic.service;

import io.ontoaxis.basic.dto.IdentityDTO;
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

}
