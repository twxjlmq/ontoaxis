package io.ontoaxis.platform.security.authorization;

import java.util.Set;

import io.ontoaxis.platform.dto.AuthorizationSnapshotDTO;
import io.ontoaxis.platform.security.permission.PermissionEvaluator;

/**
 * 提供当前可信请求快照的功能权限判定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationService extends PermissionEvaluator {

	/**
	 * @return 当前请求的配置授权快照
	 */
	AuthorizationSnapshotDTO currentSnapshot();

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
