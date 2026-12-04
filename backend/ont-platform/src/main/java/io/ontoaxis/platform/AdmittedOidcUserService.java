package io.ontoaxis.platform;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * 在标准 OIDC 用户加载完成后执行本地准入。
 *
 * <p>
 * 先委托框架加载和校验身份信息，再调用 {@link IdentityAdmissionService}；不记录 token 或完整 claims。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public class AdmittedOidcUserService extends OidcUserService {

	private static final Logger logger = LoggerFactory.getLogger(AdmittedOidcUserService.class);

	private final IdentityAdmissionService identityAdmissionService;

	/**
	 * 创建准入用户服务。
	 * @param identityAdmissionService 当前身份准入规则
	 */
	public AdmittedOidcUserService(IdentityAdmissionService identityAdmissionService) {
		this.identityAdmissionService = identityAdmissionService;
	}

	@Override
	public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
		OidcUser oidcUser = super.loadUser(userRequest);
		if (!this.identityAdmissionService.isAdmitted(oidcUser.getIssuer().toString(), oidcUser.getSubject())) {
			logger.warn("OIDC 身份本地准入被拒绝，原因=IDENTITY_NOT_ADMITTED");
			throw new OAuth2AuthenticationException("identity_not_admitted");
		}
		logger.info("OIDC 身份准入通过，registration={}", userRequest.getClientRegistration().getRegistrationId());
		return oidcUser;
	}

}
