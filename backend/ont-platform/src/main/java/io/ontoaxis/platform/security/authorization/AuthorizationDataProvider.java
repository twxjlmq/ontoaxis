package io.ontoaxis.platform.security.authorization;

import io.ontoaxis.platform.dto.AuthorizationSnapshotDTO;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;

/**
 * 由配置数据拥有模块提供授权配置快照，不暴露业务仓储或事务锁设施。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationDataProvider {

	/**
	 * 读取当前授权配置快照。
	 * @param identity 已验证身份
	 * @return 当前生效授权快照
	 */
	AuthorizationSnapshotDTO loadAuthorization(AuthenticatedIdentity identity);

}
