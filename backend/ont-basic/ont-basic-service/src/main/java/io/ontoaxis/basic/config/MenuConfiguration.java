package io.ontoaxis.basic.config;

import java.util.List;

import io.ontoaxis.core.config.DataChangeConfiguration;
import io.ontoaxis.core.dto.NavigationItemDTO;
import io.ontoaxis.core.security.authorization.NavigationDataProvider;
import io.ontoaxis.basic.integration.authorization.MenuPermissionDataProvider;
import io.ontoaxis.basic.repository.MenuRepository;
import io.ontoaxis.basic.service.impl.DefaultMenuAuthorizationService;
import io.ontoaxis.basic.service.impl.DefaultMenuService;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 装配菜单服务及只读资源、导航数据来源；权限目录由 Controller 注解统一收集。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@org.springframework.context.annotation.ComponentScan(basePackages = "io.ontoaxis.basic.service.impl",
		useDefaultFilters = false,
		includeFilters = @org.springframework.context.annotation.ComponentScan.Filter(
				type = org.springframework.context.annotation.FilterType.ASSIGNABLE_TYPE,
				classes = { DefaultMenuService.class, DefaultMenuAuthorizationService.class }))
@Import({ SystemPersistenceConfiguration.class, DataChangeConfiguration.class, OperationTypeConfiguration.class })

public class MenuConfiguration {

	/**
	 * 提供菜单真实版本与权限绑定，不依赖角色业务装配。
	 * @param menuRepository 菜单持久化与绑定查询
	 * @return 菜单资源数据来源
	 */
	@Bean
	MenuPermissionDataProvider menuPermissionDataProvider(MenuRepository menuRepository) {
		return new MenuPermissionDataProvider(menuRepository);
	}

	/** 提供只读导航配置，不计算当前主体可见范围。 */
	@Bean
	NavigationDataProvider navigationDataProvider(MenuRepository menuRepository) {
		return new NavigationDataProvider() {
			@Override
			public List<NavigationItemDTO> findMenus() {
				return menuRepository.findMenus()
					.stream()
					.map(menu -> new NavigationItemDTO(menu.id(), menu.parentId(), menu.menuType(), menu.name(),
							menu.icon(), menu.sortOrder(), menu.enabled(), menu.entryCode(), menu.version(),
							menu.routePath(), menu.accessPermissionCode(), menu.operations()))
					.toList();
			}

		};
	}

}
