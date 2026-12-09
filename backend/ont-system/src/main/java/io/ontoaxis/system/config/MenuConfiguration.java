package io.ontoaxis.system.config;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.config.DataChangeConfiguration;
import io.ontoaxis.platform.dto.NavigationItemDTO;
import io.ontoaxis.platform.event.DataChangePublisher;
import io.ontoaxis.platform.security.authorization.NavigationDataProvider;
import io.ontoaxis.system.integration.authorization.MenuPermissionDataProvider;
import io.ontoaxis.system.repository.impl.JooqMenuRepository;
import io.ontoaxis.system.repository.impl.JooqOperationTypeRepository;
import io.ontoaxis.system.repository.impl.JooqPermissionRepository;
import io.ontoaxis.system.service.MenuAuthorizationService;
import io.ontoaxis.system.service.MenuService;
import io.ontoaxis.system.service.impl.DefaultMenuAuthorizationService;
import io.ontoaxis.system.service.impl.DefaultMenuService;
import org.jooq.DSLContext;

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
@Import({ DataChangeConfiguration.class, OperationTypeConfiguration.class })

public class MenuConfiguration {

	/**
	 * 提供菜单真实版本与权限绑定，不依赖角色业务装配。
	 * @param dslContext 可选业务数据库
	 * @return 菜单资源数据来源
	 */
	@Bean
	MenuPermissionDataProvider menuPermissionDataProvider(Optional<DSLContext> dslContext) {
		return new MenuPermissionDataProvider(new JooqMenuRepository(dslContext));
	}

	/**
	 * 创建菜单服务。
	 * @param dslContext 数据库上下文
	 * @param capabilityRegistry 能力目录
	 * @param dataChangePublisher 提交后变更通知
	 * @return 菜单用例
	 */
	@Bean
	MenuService menuService(Optional<DSLContext> dslContext, CapabilityRegistry capabilityRegistry,
			DataChangePublisher dataChangePublisher) {
		return new DefaultMenuService(new JooqMenuRepository(dslContext), capabilityRegistry, dataChangePublisher,
				new JooqOperationTypeRepository(dslContext), new JooqPermissionRepository(dslContext));
	}

	/**
	 * 创建供角色管理使用的完整菜单权限目录。
	 * @param dslContext 本模块数据源
	 * @return 只读授权目录用例
	 */
	@Bean
	MenuAuthorizationService menuAuthorizationService(Optional<DSLContext> dslContext) {
		return new DefaultMenuAuthorizationService(new JooqMenuRepository(dslContext));
	}

	/** 提供只读导航配置，不计算当前主体可见范围。 */
	@Bean
	NavigationDataProvider navigationDataProvider(Optional<DSLContext> dslContext) {
		JooqMenuRepository repository = new JooqMenuRepository(dslContext);
		return new NavigationDataProvider() {
			@Override
			public List<NavigationItemDTO> findMenus() {
				return repository.findAll()
					.stream()
					.map(menu -> new NavigationItemDTO(menu.id(), menu.parentId(), menu.menuType(), menu.name(),
							menu.icon(), menu.sortOrder(), menu.enabled(), menu.entryCode(), menu.version(),
							menu.routePath(), menu.accessPermissionCode(), menu.operations()))
					.toList();
			}

		};
	}

}
