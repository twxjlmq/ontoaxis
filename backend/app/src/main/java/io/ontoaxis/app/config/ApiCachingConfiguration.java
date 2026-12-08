package io.ontoaxis.app.config;

import io.ontoaxis.platform.web.NoStoreInterceptor;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 为会话、访问控制及系统管理API统一注册禁止缓存策略。
 * <p>
 * 静态资源、文档及未来其它业务API不由此配置覆盖；安全过滤器提前返回由安全链维护缓存头。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
public class ApiCachingConfiguration implements WebMvcConfigurer {

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new NoStoreInterceptor())
			.addPathPatterns("/api/session/**", "/api/access/**", "/api/system/**");
	}

}
