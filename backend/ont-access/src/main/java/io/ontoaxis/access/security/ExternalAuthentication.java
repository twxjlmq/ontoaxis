package io.ontoaxis.access.security;

import java.util.List;

import io.ontoaxis.access.dto.CredentialIdentityDTO;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.security.authentication.AbstractAuthenticationToken;

/**
 * 无状态外部身份，仅保存已核验的请求快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class ExternalAuthentication extends AbstractAuthenticationToken {

	private static final long serialVersionUID = 1L;

	private final transient EffectiveAuthorizationDTO authorization;

	private final transient CredentialIdentityDTO credential;

	/**
	 * 仅供本包的外部凭据认证器建立可信身份。
	 * @param authorization 本次限定后的授权
	 * @param credential 当前凭据元数据
	 */
	ExternalAuthentication(EffectiveAuthorizationDTO authorization, CredentialIdentityDTO credential) {
		super(List.of());
		this.authorization = authorization;
		this.credential = credential;
		super.setAuthenticated(true);
	}

	@Override
	public AuthenticatedIdentity getPrincipal() {
		return this.authorization.identity();
	}

	@Override
	public Object getCredentials() {
		return null;
	}

	/**
	 * @return 本次调用实际授权
	 */
	public EffectiveAuthorizationDTO authorization() {
		return this.authorization;
	}

	/**
	 * @return 待复核版本的凭据元数据
	 */
	public CredentialIdentityDTO credential() {
		return this.credential;
	}

	@Override
	public String toString() {
		return "ExternalAuthentication";
	}

}
