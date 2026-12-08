package io.ontoaxis.platform.controller;

import java.net.URI;

import io.ontoaxis.platform.config.LoginRedirectProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 将本机后端首页桥接到已配置的前端地址，支持既有 OIDC 退出回调。
 *
 * <p>
 * 生产浏览器首页由 Nginx 提供；默认同源配置下直接访问后端根路径返回 404， 避免自重定向。不托管前端资源，也不从请求中接收跳转地址。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "loginLanding", description = "将本机后端首页桥接到已配置的前端地址，支持既有 OIDC 退出回调。")
@RestController
public class LoginLandingController {

	private final LoginRedirectProperties loginRedirectProperties;

	/**
	 * 创建本机登录落地桥接入口。
	 * @param loginRedirectProperties 已校验的前端返回地址
	 */
	public LoginLandingController(LoginRedirectProperties loginRedirectProperties) {
		this.loginRedirectProperties = loginRedirectProperties;
	}

	/**
	 * 将直接访问后端根路径的浏览器带回明确配置的开发首页。
	 * @return 开发配置返回 302；默认同源配置返回 404
	 */
	@Operation(operationId = "loginLandingFrontendLanding", summary = "将直接访问后端根路径的浏览器带回明确配置的开发首页。")
	@GetMapping("/")
	public ResponseEntity<Void> frontendLanding() {
		if ("/".equals(this.loginRedirectProperties.successUrl())) {
			return ResponseEntity.notFound().build();
		}
		return ResponseEntity.status(302).location(URI.create(this.loginRedirectProperties.successUrl())).build();
	}

}
