package io.ontoaxis.system.config;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.access.service.AuthorizationService;
import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.ModuleCapabilityProvider;
import io.ontoaxis.platform.capability.NavigationEntry;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.config.PermissionInterceptionConfiguration;
import io.ontoaxis.system.repository.JooqMenuRepository;
import io.ontoaxis.system.service.DefaultMenuService;
import io.ontoaxis.system.service.MenuService;
import org.jooq.DSLContext;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 装配菜单服务与受控模块能力声明。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@Import(PermissionInterceptionConfiguration.class)
public class MenuConfiguration {

	/**
	 * 创建菜单服务。
	 * @param dslContext 数据库上下文
	 * @param authorizationService 权限服务
	 * @param capabilityRegistry 能力目录
	 * @param operationAuditService 同事务审计服务
	 * @return 菜单用例
	 */
	@Bean
	MenuService menuService(Optional<DSLContext> dslContext, AuthorizationService authorizationService,
			CapabilityRegistry capabilityRegistry, OperationAuditService operationAuditService) {
		return new DefaultMenuService(new JooqMenuRepository(dslContext), authorizationService, capabilityRegistry,
				operationAuditService);
	}

	/**
	 * 注册菜单管理能力。
	 * @return 可信模块声明
	 */
	@Bean
	ModuleCapabilityProvider systemMenuCapabilityProvider() {
		return new SystemMenuCapabilities();
	}

	/**
	 * 声明系统菜单管理权限和固定页面入口。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	static class SystemMenuCapabilities implements ModuleCapabilityProvider {

		@Override
		public List<PermissionDefinition> permissions() {
			return List.of(new PermissionDefinition(MenuService.MANAGE_PERMISSION, "管理菜单", "system"));
		}

		@Override
		public List<NavigationEntry> entries() {
			return List
				.of(new NavigationEntry("system.menus", "菜单管理", "Setting", Set.of(MenuService.MANAGE_PERMISSION)));
		}

	}

}
