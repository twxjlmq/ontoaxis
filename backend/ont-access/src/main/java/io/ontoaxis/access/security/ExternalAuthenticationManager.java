package io.ontoaxis.access.security;

import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;

import io.ontoaxis.access.dto.CredentialIdentityDTO;
import io.ontoaxis.access.service.CredentialService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.authorization.MachineRoleProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.identity.RoleAdmissionLookup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * 外部 Bearer 身份校验，逐请求核实目录、停用状态和当前业务权限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public final class ExternalAuthenticationManager implements AuthenticationManager {

	private static final Logger logger = LoggerFactory.getLogger(ExternalAuthenticationManager.class);

	private static final Pattern PERSONAL = Pattern.compile(PersonalToken.PREFIX + "[A-Za-z0-9_-]{43}");

	private final CredentialService credentialService;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final RoleAdmissionLookup roleAdmissionLookup;

	private final AuthorizationDataProvider authorizationDataProvider;

	private final MachineRoleProvider machineRoleProvider;

	private final JwtDecoder jwtDecoder;

	private final String audience;

	/**
	 * 仅使用服务端已配置的 Keycloak 签发者和公钥地址。
	 * @param credentialService 凭据服务
	 * @param identityPlatformDirectory 身份平台目录
	 * @param roleAdmissionLookup 本地停用门禁
	 * @param authorizationDataProvider 个人授权
	 * @param machineRoleProvider 机器角色
	 * @param clientRegistrationRepository 受信任的身份平台配置
	 * @param audience 机器令牌目标服务
	 */
	public ExternalAuthenticationManager(CredentialService credentialService,
			IdentityPlatformDirectory identityPlatformDirectory, RoleAdmissionLookup roleAdmissionLookup,
			AuthorizationDataProvider authorizationDataProvider, MachineRoleProvider machineRoleProvider,
			ClientRegistrationRepository clientRegistrationRepository,
			@Value("${ontoaxis.integration.audience:ontoaxis-api}") String audience) {
		this.credentialService = credentialService;
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.roleAdmissionLookup = roleAdmissionLookup;
		this.authorizationDataProvider = authorizationDataProvider;
		this.machineRoleProvider = machineRoleProvider;
		this.audience = audience;
		this.jwtDecoder = new SupplierJwtDecoder(() -> {
			NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(
					clientRegistrationRepository.findByRegistrationId("keycloak").getProviderDetails().getJwkSetUri())
				.build();
			decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(
					clientRegistrationRepository.findByRegistrationId("keycloak").getProviderDetails().getIssuerUri()));
			return decoder;
		});
	}

	@Override
	public Authentication authenticate(Authentication authentication) {
		if (!(authentication instanceof BearerTokenAuthenticationToken bearer))
			throw rejected();
		try {
			String token = bearer.getToken();
			return token.startsWith(PersonalToken.PREFIX) ? authenticatePersonalToken(token)
					: authenticateMachineToken(this.jwtDecoder.decode(token));
		}
		catch (BadCredentialsException exception) {
			throw exception;
		}
		catch (RuntimeException exception) {
			logger.debug("外部凭据校验失败，分类={}", exception.getClass().getSimpleName());
			throw rejected();
		}
	}

	/**
	 * 查询个人令牌摘要并以实时目录身份读取当前授权。
	 * @param token 原始个人令牌
	 * @return 受范围限制的请求身份
	 */
	private ExternalAuthentication authenticatePersonalToken(String token) {
		if (!PERSONAL.matcher(token).matches())
			throw rejected();
		CredentialIdentityDTO value = this.credentialService.findToken(PersonalToken.digest(token));
		checkAdmission(value);
		DirectoryUser user = this.identityPlatformDirectory.getUser(value.subject());
		if (!user.enabled() || !value.subject().equals(user.id()))
			throw rejected();
		AuthenticatedIdentity identity = new AuthenticatedIdentity(value.issuer(), user.id(), user.username(),
				user.displayName());
		return restrict(value, this.authorizationDataProvider.loadAuthorization(identity));
	}

	/**
	 * 校验机器令牌的受众、类型、签发时间、寿命及服务账号绑定。
	 * @param jwt 已验签且来自受信任签发者的令牌
	 * @return 受范围限制的服务身份
	 */
	private ExternalAuthentication authenticateMachineToken(Jwt jwt) {
		Instant issued = jwt.getIssuedAt();
		Instant expires = jwt.getExpiresAt();
		Instant now = Instant.now();
		String clientId = jwt.getClaimAsString("azp");
		if (issued == null || issued.isAfter(now) || expires == null || !expires.isAfter(now)
				|| Duration.between(issued, expires).compareTo(Duration.ofMinutes(5)) > 0
				|| (jwt.getNotBefore() != null && jwt.getNotBefore().isAfter(now)) || this.audience.isBlank()
				|| jwt.getAudience() == null || !jwt.getAudience().contains(this.audience)
				|| !"Bearer".equals(jwt.getClaimAsString("typ")) || clientId == null || clientId.isBlank())
			throw rejected();
		CredentialIdentityDTO value = this.credentialService.findMachine(jwt.getIssuer().toString(), clientId);
		if (!value.subject().equals(jwt.getSubject()) || issued.isBefore(value.validAfter().toInstant()))
			throw rejected();
		checkAdmission(value);
		if (!value.subject().equals(this.identityPlatformDirectory.getServiceAccountSubject(clientId)))
			throw rejected();
		AuthenticatedIdentity identity = new AuthenticatedIdentity(value.issuer(), value.subject(), clientId);
		return restrict(value, this.machineRoleProvider.loadMachineAuthorization(identity, value.roleId()));
	}

	/**
	 * 校验目录签发者和本地停用状态。
	 * @param value 凭据绑定
	 */
	private void checkAdmission(CredentialIdentityDTO value) {
		if (!value.issuer().equals(this.identityPlatformDirectory.issuer())
				|| this.roleAdmissionLookup.isSuspended(value.issuer(), value.subject()))
			throw rejected();
	}

	/**
	 * 外部凭据只允许使用初始授权范围内仍然有效的权限。
	 * @param value 登记时的身份和范围
	 * @param current 当前授权
	 * @return 权限取交集后的请求身份
	 */
	private ExternalAuthentication restrict(CredentialIdentityDTO value, EffectiveAuthorizationDTO current) {
		if (!value.issuer().equals(current.identity().issuer())
				|| !value.subject().equals(current.identity().subject()))
			throw rejected();
		return new ExternalAuthentication(CredentialScopes.restrict(current, value.scopes()), value);
	}

	/**
	 * 对外统一失败信息，禁止包含原始凭据。
	 * @return 外部身份认证错误
	 */
	private static BadCredentialsException rejected() {
		return new BadCredentialsException("访问凭据校验失败");
	}

}
