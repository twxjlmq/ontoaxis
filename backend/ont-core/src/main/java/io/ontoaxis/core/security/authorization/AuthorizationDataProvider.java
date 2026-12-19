package io.ontoaxis.core.security.authorization;

import java.util.Set;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 由配置数据拥有模块提供有效授权配置，不暴露业务仓储或事务锁设施。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationDataProvider {

	/**
	 * 读取当前有效授权配置。
	 * @param identity 已验证身份
	 * @return 当前生效的角色、权限及数据范围配置
	 */
	EffectiveAuthorizationDTO loadAuthorization(AuthenticatedIdentity identity);

	/**
	 * 查询直接分配和群组映射的有效角色主键。未提供稳定标识时不得用角色编码代替。
	 * @param identity 已验证身份
	 * @return 当前生效的角色主键集合
	 */
	default Set<String> effectiveRoleIds(AuthenticatedIdentity identity) {
		return Set.of();
	}

}
