package io.ontoaxis.platform.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 在MVC执行前统一禁止响应缓存，覆盖正常返回及后续异常响应。
 * <p>
 * 仅负责响应头；适用路径由app配置，不在通用实现中硬编码业务地址，不执行授权。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class NoStoreInterceptor implements HandlerInterceptor {

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
		return true;
	}

}
