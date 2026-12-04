package io.ontoaxis.access;

import io.ontoaxis.platform.IdentityAdmissionService;
import io.ontoaxis.access.service.AdministratorService;

import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Service;

/**
 * 复用 OAuth2 Client 的可信签发者，与持久管理员授权或显式主体白名单共同执行准入。
 *
 * <p>
 * 签发者只从 {@link ClientRegistrationRepository} 获取，避免维护第二份身份源地址。 不会根据用户名或 Keycloak
 * 角色推断管理员；首次用户名引导由 system 初始化服务负责。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@Service
public class DefaultIdentityAdmissionService implements IdentityAdmissionService {

	private final IdentityAdmissionProperties identityAdmissionProperties;

	private final AdministratorService administratorService;

	private final ClientRegistrationRepository clientRegistrationRepository;

	/**
	 * 创建初始准入服务。
	 * @param identityAdmissionProperties 明确批准的本地身份范围
	 * @param administratorService 本枢稳定身份管理员授权
	 * @param clientRegistrationRepository OAuth2 标准配置生成的可信 client 注册信息
	 */
	public DefaultIdentityAdmissionService(IdentityAdmissionProperties identityAdmissionProperties,
			ClientRegistrationRepository clientRegistrationRepository, AdministratorService administratorService) {
		this.identityAdmissionProperties = identityAdmissionProperties;
		this.administratorService = administratorService;
		this.clientRegistrationRepository = clientRegistrationRepository;
	}

	@Override
	public boolean isAdmitted(String issuer, String subject) {
		if (issuer == null || subject == null) {
			return false;
		}
		ClientRegistration clientRegistration = this.clientRegistrationRepository.findByRegistrationId("keycloak");
		return clientRegistration != null && issuer.equals(clientRegistration.getProviderDetails().getIssuerUri())
				&& (this.administratorService.isAdministrator(issuer, subject)
						|| this.identityAdmissionProperties.allowedSubjects().contains(subject));
	}

}
