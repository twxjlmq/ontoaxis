package io.ontoaxis.app;

import java.util.List;
import java.util.Set;
import io.ontoaxis.platform.capability.CapabilityRegistry;
import io.ontoaxis.platform.capability.ModuleCapabilityProvider;
import io.ontoaxis.platform.capability.NavigationEntry;
import io.ontoaxis.platform.capability.PermissionDefinition;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证可信模块能力注册拒绝重复、未知授权及非内部页面。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
class CapabilityRegistryTest {

	/**
	 * 同一目录定义同时提供权限和页面的受控来源。
	 */
	@Test
	void registersControlledEntriesAndPermissions() {
		var registry = new CapabilityRegistry(List.of(provider("system:menu:manage", "/system/menus")));
		assertThat(registry.permissions()).hasSize(1);
		assertThat(registry.entries()).extracting(NavigationEntry::entryCode).containsExactly("system.menus");
		assertThatThrownBy(() -> registry.entries().clear()).isInstanceOf(UnsupportedOperationException.class);
	}

	/**
	 * 重复定义与未声明的权限不能在启动时悄悄覆盖。
	 */
	@Test
	void rejectsDuplicateAndUnknownPermissions() {
		var provider = provider("system:menu:manage", "/system/menus");
		assertThatThrownBy(() -> new CapabilityRegistry(List.of(provider, provider)))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new CapabilityRegistry(List.of(new ModuleCapabilityProvider() {
			@Override
			public List<PermissionDefinition> permissions() {
				return List.of();
			}

			@Override
			public List<NavigationEntry> entries() {
				return provider.entries();
			}
		}))).isInstanceOf(IllegalArgumentException.class);
	}

	/**
	 * 外部 URL、组件脚本和空权限不能作为管理入口。
	 */
	@Test
	void rejectsUntrustedPathsAndEmptyRequirements() {
		for (String path : List.of("//evil.invalid", "https://evil.invalid", "/../admin", "/admin?x=1", "/admin#x",
				"/admin%2fsecret")) {
			assertThatThrownBy(() -> provider("system:menu:manage", path)).isInstanceOf(IllegalArgumentException.class);
		}
		assertThatThrownBy(() -> new NavigationEntry("system.menus", "菜单", "/system/menus", "Setting", Set.of()))
			.isInstanceOf(IllegalArgumentException.class);
	}

	/**
	 * 创建测试模块提供者。
	 * @param code 权限编码
	 * @param path 页面路径
	 * @return 测试声明
	 */
	private ModuleCapabilityProvider provider(String code, String path) {
		var permission = new PermissionDefinition(code, "菜单管理", "system");
		var entry = new NavigationEntry("system.menus", "菜单管理", path, "Setting", Set.of(code));
		return new ModuleCapabilityProvider() {
			@Override
			public List<PermissionDefinition> permissions() {
				return List.of(permission);
			}

			@Override
			public List<NavigationEntry> entries() {
				return List.of(entry);
			}
		};
	}

}
