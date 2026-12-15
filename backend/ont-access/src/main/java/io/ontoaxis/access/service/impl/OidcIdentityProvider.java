package io.ontoaxis.access.service.impl;

import java.util.Optional;

import io.ontoaxis.access.security.ExternalAuthentication;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

/**
 * 解析经过认证的OIDC主体，并按OAuth2客户端配置核验可信签发者。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class OidcIdentityProvider implements io.ontoaxis.core.security.identity.CurrentIdentityProvider {

	private final Optional<ClientRegistrationRepository> clientRegistrationRepository;

	/**
	 * 装配此服务的明确协作者。
	 * @param clientRegistrationRepository 可缺省的可信身份源配置
	 */
	public OidcIdentityProvider(Optional<ClientRegistrationRepository> clientRegistrationRepository) {
		this.clientRegistrationRepository = clientRegistrationRepository;
	}

	/**
	 * 取得可信当前身份。
	 * @return 经过认证和签发者检查的当前身份
	 */
	public AuthenticatedIdentity getCurrentIdentity() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication instanceof ExternalAuthentication external && external.isAuthenticated())
			return external.getPrincipal();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof OidcUser user)) {
			throw new BusinessException(401, "AUTHENTICATION_REQUIRED", "请先登录");
		}
		if (user.getIssuer() == null || !isTrustedIssuer(user.getIssuer().toString())) {
			throw new BusinessException(401, "UNTRUSTED_IDENTITY", "身份源不可信");
		}
		return AuthenticatedIdentity.fromOidcUser(user);
	}

	/**
	 * 校验签发者是否属于配置的可信身份源。
	 * @param issuer 目标身份的可信签发者
	 * @return 与至少一个配置签发者精确匹配时为true
	 */
	public boolean isTrustedIssuer(String issuer) {
		if (issuer == null || this.clientRegistrationRepository.isEmpty()) {
			return false;
		}
		ClientRegistrationRepository repository = this.clientRegistrationRepository.get();
		ClientRegistration keycloak = repository.findByRegistrationId("keycloak");
		if (keycloak != null && issuer.equals(keycloak.getProviderDetails().getIssuerUri())) {
			return true;
		}
		if (repository instanceof Iterable<?> registrations) {
			for (Object value : registrations) {
				if (value instanceof ClientRegistration registration
						&& issuer.equals(registration.getProviderDetails().getIssuerUri())) {
					return true;
				}
			}
		}
		return false;
	}

}
