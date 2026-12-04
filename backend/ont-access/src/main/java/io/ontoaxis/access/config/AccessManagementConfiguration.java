package io.ontoaxis.access.config;

import java.util.List;
import java.util.Set;
import java.util.Optional;
import io.ontoaxis.access.repository.AccessManagementRepository;
import io.ontoaxis.access.repository.JooqAccessManagementRepository;
import io.ontoaxis.access.service.AccessManagementService;
import io.ontoaxis.platform.capability.ModuleCapabilityProvider;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.capability.NavigationEntry;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import org.jooq.DSLContext;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/**
 * 装配角色管理、可信模块权限目录及启动同步。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@Configuration(proxyBeanMethods = false)
public class AccessManagementConfiguration {

	/**
	 * 装配使用业务数据库的角色管理持久层。
	 * @param dslContext 可缺省的业务数据库上下文
	 * @return 用例执行结果
	 */
	@Bean
	AccessManagementRepository accessManagementRepository(Optional<DSLContext> dslContext) {
		return new JooqAccessManagementRepository(dslContext);
	}

	/**
	 * 装配显式鉴权的角色管理服务。
	 * @param accessManagementRepository 访问管理持久化能力
	 * @param capabilityRegistry 由可信模块声明汇总的目录
	 * @param clientRegistrationRepository 用于核验签发者的客户端配置
	 * @return 用例执行结果
	 */
	@Bean
	AccessManagementService accessManagementService(AccessManagementRepository accessManagementRepository,
			Optional<CapabilityRegistry> capabilityRegistry,
			Optional<ClientRegistrationRepository> clientRegistrationRepository) {
		return new AccessManagementService(accessManagementRepository, capabilityRegistry,
				clientRegistrationRepository);
	}

	/**
	 * 在应用启动时同步模块权限定义。
	 * @param accessManagementService 显式校验当前身份的管理用例
	 * @return 用例执行结果
	 */
	@Bean
	ApplicationRunner accessCapabilitySynchronization(AccessManagementService accessManagementService) {
		return arguments -> accessManagementService.synchronizeCapabilities();
	}

	/**
	 * 声明角色管理权限和对应受控页面入口。
	 * @return 用例执行结果
	 */
	@Bean
	ModuleCapabilityProvider accessCapabilities() {
		return new ModuleCapabilityProvider() {
			@Override
			public List<PermissionDefinition> permissions() {
				return List.of(new PermissionDefinition(AccessManagementService.MANAGE, "管理系统角色授权", "access"));
			}

			@Override
			public List<NavigationEntry> entries() {
				return List.of(new NavigationEntry("access.roles", "角色授权", "/access/roles", "User",
						Set.of(AccessManagementService.MANAGE)));
			}
		};
	}

}
