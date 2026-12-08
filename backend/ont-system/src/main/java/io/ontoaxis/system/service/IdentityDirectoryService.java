package io.ontoaxis.system.service;

import io.ontoaxis.platform.security.identity.IdentityObservationService;
import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.system.model.IdentityModel;

/**
 * 提供外部身份显示目录查询及可信身份登记契约，不管理身份平台账号。
 * <p>
 * 登录观察回调继承自IdentityObservationService，登记不授予应用权限。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityDirectoryService extends IdentityObservationService {

	/**
	 * 在当前管理权限下查询已登记身份。
	 * @param q 主体标识、用户名或姓名/昵称搜索词
	 * @param page 从1开始的页码
	 * @param size 每页数量
	 * @return 匹配身份的分页结果
	 */
	AccessPage<IdentityModel> findIdentities(String q, int page, int size);

}
