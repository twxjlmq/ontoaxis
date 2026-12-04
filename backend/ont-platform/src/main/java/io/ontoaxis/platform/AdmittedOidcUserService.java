package io.ontoaxis.platform;

import java.util.Optional;

import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.identity.IdentityInitializationService;
import io.ontoaxis.platform.security.identity.IdentityObservationService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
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

	private final Optional<IdentityInitializationService> identityInitializationService;

	private final Optional<IdentityObservationService> identityObservationService;

	/**
	 * 创建准入用户服务。
	 * @param identityAdmissionService 当前身份准入规则
	 * @param identityInitializationService 显式开启的一次性初始化扩展
	 */
	public AdmittedOidcUserService(IdentityAdmissionService identityAdmissionService,
			Optional<IdentityInitializationService> identityInitializationService) {
		this(identityAdmissionService, identityInitializationService, Optional.empty());
	}

	/**
	 * 创建含最小身份登记的登录服务。
	 * @param identityAdmissionService 本地准入判定
	 * @param identityInitializationService 一次性管理员初始化
	 * @param identityObservationService 可选的可信身份展示映射
	 */
	public AdmittedOidcUserService(IdentityAdmissionService identityAdmissionService,
			Optional<IdentityInitializationService> identityInitializationService,
			Optional<IdentityObservationService> identityObservationService) {
		this.identityAdmissionService = identityAdmissionService;
		this.identityInitializationService = identityInitializationService;
		this.identityObservationService = identityObservationService;
	}

	@Override
	public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
		OidcUser oidcUser = super.loadUser(userRequest);
		try {
			this.identityObservationService
				.ifPresent(service -> service.observe(new AuthenticatedIdentity(oidcUser.getIssuer().toString(),
						oidcUser.getSubject(), oidcUser.getPreferredUsername())));
		}
		catch (RuntimeException exception) {
			logger.error("可信身份登记失败，登录拒绝，异常类型={}", exception.getClass().getSimpleName());
			throw new OAuth2AuthenticationException(new OAuth2Error("identity_observation_unavailable"), "无法完成登录身份登记",
					exception);
		}
		try {
			this.identityInitializationService.ifPresent(
					service -> service.initializeIfEligible(new AuthenticatedIdentity(oidcUser.getIssuer().toString(),
							oidcUser.getSubject(), oidcUser.getPreferredUsername())));
		}
		catch (RuntimeException exception) {
			logger.error("系统初始化未完成，登录拒绝，异常类型={}", exception.getClass().getSimpleName());
			throw new OAuth2AuthenticationException(new OAuth2Error("initialization_unavailable"), "无法完成系统初始化",
					exception);
		}
		if (!this.identityAdmissionService.isAdmitted(oidcUser.getIssuer().toString(), oidcUser.getSubject())) {
			logger.warn("OIDC 身份本地准入被拒绝，原因=IDENTITY_NOT_ADMITTED");
			throw new OAuth2AuthenticationException("identity_not_admitted");
		}
		logger.info("OIDC 身份准入通过，registration={}", userRequest.getClientRegistration().getRegistrationId());
		return oidcUser;
	}

}
