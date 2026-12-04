package io.ontoaxis.platform.capability;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 汇总可信模块声明，拒绝冲突、未知权限和重复路径。
 * <p>
 * 目录由代码注册，菜单持久化仅引用入口编码。注册失败阻止启动，不能使用不完整目录放行。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public final class CapabilityRegistry {

	private final List<PermissionDefinition> permissions;

	private final List<NavigationEntry> entries;

	/**
	 * 创建不可变目录并检查跨模块唯一性。
	 * @param moduleCapabilityProviders 由 Spring 装配的可信模块提供者
	 */
	public CapabilityRegistry(List<ModuleCapabilityProvider> moduleCapabilityProviders) {
		this.permissions = moduleCapabilityProviders.stream()
			.flatMap(provider -> provider.permissions().stream())
			.toList();
		this.entries = moduleCapabilityProviders.stream().flatMap(provider -> provider.entries().stream()).toList();
		if (this.permissions.size() > 5000 || this.entries.size() > 500) {
			throw new IllegalArgumentException("模块能力目录超过容量限制");
		}
		Set<String> permissionCodes = new HashSet<>();
		for (PermissionDefinition permission : this.permissions) {
			if (!permissionCodes.add(permission.code())) {
				throw new IllegalArgumentException("重复的功能权限声明");
			}
		}
		Set<String> entryCodes = new HashSet<>();
		Set<String> paths = new HashSet<>();
		for (NavigationEntry entry : this.entries) {
			if (!entryCodes.add(entry.entryCode()) || !paths.add(entry.path())
					|| !permissionCodes.containsAll(entry.requiredPermissions())) {
				throw new IllegalArgumentException("重复页面或页面引用了未注册权限");
			}
		}
	}

	/**
	 * @return 不可变的已注册权限目录
	 */
	public List<PermissionDefinition> permissions() {
		return this.permissions;
	}

	/**
	 * @return 不可变的已注册内部页面目录
	 */
	public List<NavigationEntry> entries() {
		return this.entries;
	}

}
