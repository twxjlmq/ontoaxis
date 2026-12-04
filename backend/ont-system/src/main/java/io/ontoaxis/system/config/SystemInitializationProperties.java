package io.ontoaxis.system.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 定义首次初始化的显式开关和初始管理员用户名。
 *
 * @param enabled 是否允许待初始化系统接受用户名引导
 * @param adminUsername 与可信 preferred_username 精确匹配的用户名
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@ConfigurationProperties("ontoaxis.system.initialization")
public record SystemInitializationProperties(boolean enabled, String adminUsername) {

	/**
	 * 验证开启初始化时必须显式提供管理员用户名。
	 * @param enabled 初始化开关
	 * @param adminUsername 预先确认已存在且不会被其他人注册或改名占用的用户名
	 * @throws IllegalArgumentException 开关开启但用户名为空
	 */
	public SystemInitializationProperties {
		if (enabled && (adminUsername == null || adminUsername.isBlank())) {
			throw new IllegalArgumentException("开启首次初始化时必须配置 ontoaxis.system.initialization.admin-username");
		}
	}
}
