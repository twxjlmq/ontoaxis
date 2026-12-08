package io.ontoaxis.access.config;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.access.service.DataScopeService;
import io.ontoaxis.access.service.NavigationService;
import io.ontoaxis.access.service.impl.DataScopeConditionFactory;
import io.ontoaxis.access.service.impl.DefaultAuthorizationService;
import io.ontoaxis.access.service.impl.DefaultDataScopeService;
import io.ontoaxis.access.service.impl.DefaultNavigationService;
import io.ontoaxis.access.service.impl.OidcIdentityProvider;
import io.ontoaxis.platform.dto.NavigationItemDTO;
import io.ontoaxis.platform.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.platform.security.authorization.NavigationDataProvider;
import io.ontoaxis.platform.security.identity.IdentityPlatformDirectory;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/**
 * 装配身份验证、请求授权执行及范围计算，不读取系统业务仓储。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)

@Import({ IdentityAdmissionConfiguration.class, IdentityPlatformConfiguration.class,
		PermissionInterceptionConfiguration.class })
public class AccessAuthorizationConfiguration {

	/**
	 * 创建可信当前身份提供端。
	 */
	@Bean
	OidcIdentityProvider oidcIdentityProvider(Optional<ClientRegistrationRepository> registrations) {
		return new OidcIdentityProvider(registrations);
	}

	/**
	 * 创建请求级权限执行端。
	 */
	@Bean
	DefaultAuthorizationService authorizationService(AuthorizationDataProvider provider,
			OidcIdentityProvider identities) {
		return new DefaultAuthorizationService(provider, identities);
	}

	/**
	 * 创建范围执行引擎。
	 */
	@Bean
	DataScopeService dataScopeService(OidcIdentityProvider identities, IdentityPlatformDirectory directory,
			DefaultAuthorizationService authorizationService) {
		return new DefaultDataScopeService(identities, directory, authorizationService);
	}

	/**
	 * 创建中立范围条件编译器。
	 */
	@Bean
	DataScopeConditionFactory dataScopeConditionFactory() {
		return new DataScopeConditionFactory();
	}

	/**
	 * 装配导航运行时执行，延迟读取系统导航配置。
	 */
	@Bean
	NavigationService navigationService(ObjectProvider<NavigationDataProvider> provider,
			DefaultAuthorizationService authorizationService) {
		return new DefaultNavigationService(new NavigationDataProvider() {
			@Override
			public List<NavigationItemDTO> findMenus() {
				return provider.getObject().findMenus();
			}

		}, authorizationService);
	}

}
