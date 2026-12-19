package io.ontoaxis.access.service.impl;

import java.util.Set;

import io.ontoaxis.access.security.ExternalAuthentication;
import io.ontoaxis.access.security.BackgroundAuthorization;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.authorization.AuthorizationService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.CurrentIdentityProvider;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 首次使用时读取有效授权，在 Spring MVC 的请求属性中复用。没有 HTTP 请求时按当前调用读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultAuthorizationService implements AuthorizationService {

	private static final SafeLogger logger = SafeLogger.getLogger(DefaultAuthorizationService.class);

	private static final String AUTHORIZATION_ATTRIBUTE = DefaultAuthorizationService.class.getName()
			+ ".authorization";

	private final AuthorizationDataProvider authorizationDataProvider;

	private final CurrentIdentityProvider currentIdentityProvider;

	/**
	 * 创建授权执行端。
	 * @param authorizationDataProvider 系统授权配置读取端
	 * @param currentIdentityProvider 可信当前主体
	 */
	public DefaultAuthorizationService(AuthorizationDataProvider authorizationDataProvider,
			CurrentIdentityProvider currentIdentityProvider) {
		this.authorizationDataProvider = authorizationDataProvider;
		this.currentIdentityProvider = currentIdentityProvider;
	}

	@Override
	public EffectiveAuthorizationDTO currentAuthorization() {
		if (SecurityContextHolder.getContext().getAuthentication() instanceof ExternalAuthentication external
				&& external.isAuthenticated())
			return external.authorization();
		AuthenticatedIdentity background = BackgroundAuthorization.current();
		AuthenticatedIdentity identity = background == null ? this.currentIdentityProvider.getCurrentIdentity()
				: background;
		RequestAttributes request = RequestContextHolder.getRequestAttributes();
		if (request != null
				&& request.getAttribute(AUTHORIZATION_ATTRIBUTE,
						RequestAttributes.SCOPE_REQUEST) instanceof EffectiveAuthorizationDTO authorization
				&& authorization.identity().issuer().equals(identity.issuer())
				&& authorization.identity().subject().equals(identity.subject())) {
			return authorization;
		}
		EffectiveAuthorizationDTO authorization;
		try {
			authorization = this.authorizationDataProvider.loadAuthorization(identity);
		}
		catch (RuntimeException exception) {
			logger.warn("读取有效授权失败，分类={}", exception);
			throw new BusinessException(503, "AUTHORIZATION_UNAVAILABLE", "授权上下文暂不可用，请稍后重试。");
		}
		if (request != null) {
			request.setAttribute(AUTHORIZATION_ATTRIBUTE, authorization, RequestAttributes.SCOPE_REQUEST);
		}
		return authorization;
	}

	@Override
	public Set<String> currentPermissions() {
		return currentAuthorization().permissions();
	}

	@Override
	public void checkPermission(String permissionCode) {
		if (!currentPermissions().contains(permissionCode)) {
			throw new BusinessException(403, "PERMISSION_DENIED", "没有操作权限");
		}
	}

}
