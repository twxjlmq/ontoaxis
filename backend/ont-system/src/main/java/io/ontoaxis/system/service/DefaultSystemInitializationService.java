package io.ontoaxis.system.service;

import io.ontoaxis.access.service.AdministratorService;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.identity.IdentityInitializationService;
import io.ontoaxis.system.config.SystemInitializationProperties;
import io.ontoaxis.system.repository.SystemInitializationRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 在可信用户名首次匹配时协调系统状态、管理员授权与安全审计的原子提交。
 *
 * <p>
 * 先检查已验证身份及可信 issuer，再锁定固定状态行；只有未初始化时调用 {@link AdministratorService}
 * 建立授权与审计，最后标记完成。PostgreSQL 行锁跨进程生效， 任一步失败全部回滚。已完成时不因用户名配置变更或角色删除重新授权。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public class DefaultSystemInitializationService implements IdentityInitializationService {

	private static final Logger logger = LoggerFactory.getLogger(DefaultSystemInitializationService.class);

	private final SystemInitializationProperties systemInitializationProperties;

	private final SystemInitializationRepository systemInitializationRepository;

	private final AdministratorService administratorService;

	private final ClientRegistrationRepository clientRegistrationRepository;

	/**
	 * 创建首次初始化协调服务。
	 * @param systemInitializationProperties 显式初始化条件
	 * @param systemInitializationRepository 本模块状态持久边界
	 * @param administratorService access 的公开授权服务
	 * @param clientRegistrationRepository 标准 OAuth2 配置生成的可信身份源
	 */
	public DefaultSystemInitializationService(SystemInitializationProperties systemInitializationProperties,
			SystemInitializationRepository systemInitializationRepository, AdministratorService administratorService,
			ClientRegistrationRepository clientRegistrationRepository) {
		this.systemInitializationProperties = systemInitializationProperties;
		this.systemInitializationRepository = systemInitializationRepository;
		this.administratorService = administratorService;
		this.clientRegistrationRepository = clientRegistrationRepository;
	}

	@Override
	@Transactional
	public void initializeIfEligible(AuthenticatedIdentity identity) {
		if (identity == null || identity.subject() == null || identity.subject().isBlank()
				|| !this.systemInitializationProperties.adminUsername().equals(identity.username())) {
			return;
		}
		ClientRegistration registration = this.clientRegistrationRepository.findByRegistrationId("keycloak");
		if (registration == null || identity.issuer() == null
				|| !identity.issuer().equals(registration.getProviderDetails().getIssuerUri())) {
			logger.warn("首次初始化拒绝，原因=UNTRUSTED_IDENTITY_SOURCE");
			return;
		}
		if (this.systemInitializationRepository.lockAndIsInitialized()) {
			logger.debug("系统初始化已完成，跳过用户名引导");
			return;
		}
		this.administratorService.grantInitialAdministrator(identity.issuer(), identity.subject());
		this.systemInitializationRepository.markInitialized();
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				logger.info("系统首次初始化已完成，初始化版本=1，管理员授权、审计和状态已提交");
			}
		});
	}

}
