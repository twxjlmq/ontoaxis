package io.ontoaxis.basic.integration.authorization;

import io.ontoaxis.basic.service.AuthorizationQueryService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.stereotype.Component;

/**
 * 将访问模块的授权数据契约委托给基础服务；事务由查询用例管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class SystemAuthorizationDataProvider implements AuthorizationDataProvider {

	private final AuthorizationQueryService authorizationQueryService;

	/**
	 * @param authorizationQueryService 授权配置查询用例
	 */
	public SystemAuthorizationDataProvider(AuthorizationQueryService authorizationQueryService) {
		this.authorizationQueryService = authorizationQueryService;
	}

	@Override
	public EffectiveAuthorizationDTO loadAuthorization(AuthenticatedIdentity identity) {
		return this.authorizationQueryService.loadAuthorization(identity);
	}

}
