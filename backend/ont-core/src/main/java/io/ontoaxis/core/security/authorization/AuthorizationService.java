package io.ontoaxis.core.security.authorization;

import java.util.Set;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.permission.PermissionEvaluator;

/**
 * 根据当前可信身份的有效授权执行功能权限判断。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationService extends PermissionEvaluator {

	/**
	 * @return 当前可信身份的有效授权
	 */
	EffectiveAuthorizationDTO currentAuthorization();

	/**
	 * 校验权限，不满足时拒绝访问。
	 * @param code 稳定权限编码
	 */
	void requirePermission(String code);

	/**
	 * 查询当前有效且仍由模块声明的权限。
	 * @return 当前权限编码
	 */
	Set<String> currentPermissions();

}
