package io.ontoaxis.platform.config;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 定义登录成功后的固定返回地址，默认同源首页，开发时允许明确的本机前端根地址。
 *
 * <p>
 * 只读取部署配置，不接受请求参数、Host 或 Referer 作为跳转目标。 {@link LoginSecurityConfiguration}
 * 使用此配置装配成功处理器；OIDC 回调地址独立配置。
 * </p>
 *
 * @param successUrl 同源根路径或带端口的 localhost/127.0.0.1 开发服务根地址
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
@ConfigurationProperties("ontoaxis.security.login")
public record LoginRedirectProperties(String successUrl) {

	/**
	 * 补齐同源默认值并拒绝不支持的跳转目标。
	 * @param successUrl 配置的固定成功地址，未配置时为 null
	 * @throws IllegalArgumentException 地址不是同源根路径或受支持的本机开发地址
	 */
	public LoginRedirectProperties {
		successUrl = successUrl == null ? "/" : successUrl;
		if (!"/".equals(successUrl)) {
			URI target = URI.create(successUrl);
			boolean loopbackHost = "localhost".equals(target.getHost()) || "127.0.0.1".equals(target.getHost());
			boolean webScheme = "http".equals(target.getScheme()) || "https".equals(target.getScheme());
			if (!loopbackHost || !webScheme || target.getPort() < 1 || target.getPort() > 65535
					|| target.getRawUserInfo() != null || target.getRawQuery() != null
					|| target.getRawFragment() != null || !"/".equals(target.getRawPath())) {
				throw new IllegalArgumentException("登录成功地址必须为 / 或带端口的本机开发根地址");
			}
		}
	}
}
