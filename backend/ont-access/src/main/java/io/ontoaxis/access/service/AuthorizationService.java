package io.ontoaxis.access.service;

import java.util.Set;

import io.ontoaxis.platform.security.permission.PermissionEvaluator;

/**
 * 提供当前可信会话的实时功能权限判定及事务写入保护。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationService extends PermissionEvaluator {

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

	/**
	 * 在已有事务内串行化授权变更并重新鉴权。
	 * @param code 写入所需权限
	 */
	void requirePermissionForWrite(String code);

}
