package io.ontoaxis.system.service.impl;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import org.springframework.core.io.ClassPathResource;

/**
 * 校验可持久化的菜单图标编码，目录由锁定的本地Lucide数据生成。
 * <p>
 * 保留已有Element Plus编码；只接受目录项，不接受任意SVG、URL或客户端声明的新名称。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class MenuIconCatalog {

	private static final Set<String> ICONS = loadSupportedIcons();

	/** 禁止创建无状态目录实例。 */
	private MenuIconCatalog() {
	}

	/**
	 * 判断编码是否在受支持的图标目录中。
	 * @param name 菜单图标编码，可为空
	 * @return 目录中存在时为true
	 */
	static boolean supports(String name) {
		return name != null && ICONS.contains(name);
	}

	/**
	 * 加载生成目录并合并原有图标编码，资源缺失时拒绝继续。
	 * @return 不可变图标白名单
	 */
	private static Set<String> loadSupportedIcons() {
		Set<String> names = new HashSet<>(
				Set.of("Setting", "User", "Menu", "Folder", "Document", "HomeFilled", "Grid", "Tools", "DataAnalysis"));
		try (var reader = new BufferedReader(new InputStreamReader(
				new ClassPathResource("icons/lucide-menu-icons.txt").getInputStream(), StandardCharsets.UTF_8))) {
			reader.lines().filter(line -> !line.isBlank()).forEach(names::add);
		}
		catch (IOException exception) {
			throw new IllegalStateException("无法加载菜单图标目录", exception);
		}
		return Set.copyOf(names);
	}

}
