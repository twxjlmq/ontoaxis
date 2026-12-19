package io.ontoaxis.app.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.WebContentInterceptor;

/**
 * 为会话、访问控制、系统管理、数据接入及集成API统一注册禁止缓存策略。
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
		var interceptor = new WebContentInterceptor();
		interceptor.addCacheMapping(CacheControl.noStore(), "/api/session/**", "/api/access/**", "/api/system/**",
				"/api/dataconnection/**", "/api/pipeline/**", "/api/dataset/**", "/api/object/**", "/api/automation/**",
				"/api/logic/**", "/api/workshop/**", "/api/wiki/**", "/api/aip/**", "/api/lineage/**",
				"/api/integration/**");
		registry.addInterceptor(interceptor);
	}

}
