package io.ontoaxis.platform.capability;

import java.util.Set;

/**
 * 声明已编译的内部页面及其全部必要权限，不包含用户可执行代码。
 *
 * @param entryCode 稳定页面入口编码
 * @param name 页面名称
 * @param path 受控内部路由
 * @param icon 受支持的显示图标
 * @param requiredPermissions 采用 ALL 语义的非空权限集合
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public record NavigationEntry(String entryCode, String name, String path, String icon,
		Set<String> requiredPermissions) {
	/**
	 * 固定内部路径和不可变权限声明；公开页面须另行明确设计。
	 */
	public NavigationEntry {
		if (entryCode == null || !entryCode.matches("[a-z][a-z0-9.-]{0,127}") || name == null || name.isBlank()
				|| name.length() > 128 || path == null || !path.matches("/[a-z][a-z0-9-]*(/[a-z][a-z0-9-]*)*")
				|| path.length() > 255 || icon == null || icon.isBlank() || requiredPermissions == null
				|| requiredPermissions.isEmpty()) {
			throw new IllegalArgumentException("无效的内部页面声明");
		}
		requiredPermissions = Set.copyOf(requiredPermissions);
	}
}
