package io.ontoaxis.app.config;

import java.util.List;

import io.ontoaxis.platform.controller.CsrfController;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.BaseResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.models.GroupedOpenApi;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * 汇总已装配 HTTP 契约，统一文档分组、安全说明和错误响应，不实现鉴权。
 * <p>
 * Controller 声明操作，VO 声明结构；文档仍经过最终应用的登录安全链。MCP 和 CLI 本次不装配。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfiguration {

	/**
	 * 提供稳定的应用元数据和相对服务地址，避免快照包含运行端口。
	 * @param version Maven 资源过滤后的系统版本
	 * @param sessionCookieName 部署中的会话 Cookie 名称
	 * @return 公共文档元数据
	 */
	@Bean
	OpenAPI ontoAxisOpenApi(@Value("${info.app.version:0.1.0}") String version,
			@Value("${server.servlet.session.cookie.name:JSESSIONID}") String sessionCookieName) {
		return new OpenAPI()
			.info(new Info().title("OntoAxis API")
				.version(version)
				.description("浏览器使用 OAuth2 登录会话；写请求还需 /api/session/csrf 返回的 CSRF 请求头。文档安全声明不代替运行时权限检查。"))
			.servers(List.of(new Server().url("/")))
			.components(new Components()
				.addSchemas("BaseResponse", ModelConverters.getInstance().read(BaseResponse.class).get("BaseResponse"))
				.addSecuritySchemes("sessionCookie",
						new SecurityScheme().type(SecurityScheme.Type.APIKEY)
							.in(SecurityScheme.In.COOKIE)
							.name(sessionCookieName))
				.addSecuritySchemes("csrfHeader",
						new SecurityScheme().type(SecurityScheme.Type.APIKEY)
							.in(SecurityScheme.In.HEADER)
							.name("X-CSRF-TOKEN")
							.description("先调用 /api/session/csrf，复制 data.token 到此处；写请求必须提交同一会话的 token。")))
			.addSecurityItem(new SecurityRequirement().addList("sessionCookie"));
	}

	/**
	 * @return 会话公开契约，不把框架登录回调和令牌端点导出为业务工具
	 */
	@Bean
	GroupedOpenApi sessionOpenApi() {
		return group("session", "/api/session/**");
	}

	/**
	 * @return 系统管理及当前权限、导航契约
	 */
	@Bean
	GroupedOpenApi managementOpenApi() {
		return group("management", "/api/system/**", "/api/access/**");
	}

	/**
	 * 分组仅筛选实际 Controller，不手写接口或 Schema 副本。
	 * @param name 稳定分组名
	 * @param paths 当前分组路径范围
	 * @return 带公共错误语义的分组
	 */
	private GroupedOpenApi group(String name, String... paths) {
		return GroupedOpenApi.builder()
			.group(name)
			.pathsToMatch(paths)
			.addOperationCustomizer(operationDocumentation())
			.build();
	}

	/**
	 * 汇总公共拒绝状态及稳定权限编码说明，不改变 Controller 响应类型。
	 * @return 文档定制器
	 */
	@Bean
	OperationCustomizer operationDocumentation() {
		return (operation, method) -> {
			for (String code : List.of("400", "401", "403", "404", "409")) {
				if (!operation.getResponses().containsKey(code)) {
					operation.getResponses().addApiResponse(code, new ApiResponse().description(switch (code) {
						case "400" -> "参数或业务规则不满足";
						case "401" -> "未登录或会话失效";
						case "403" -> "准入、功能、数据权限或 CSRF 校验拒绝";
						case "404" -> "目标不存在";
						default -> "版本、引用或状态冲突";
					})
						.content(new Content().addMediaType("application/json", new MediaType().schema(
								new Schema<>().$ref("#/components/schemas/" + BaseResponse.class.getSimpleName())))));
				}
			}
			RequiresPermission permission = method.getMethodAnnotation(RequiresPermission.class);
			if (permission != null) {
				operation.addExtension("x-permission-code", permission.value());
			}
			if (method.hasMethodAnnotation(PostMapping.class)) {
				operation
					.setSecurity(List.of(new SecurityRequirement().addList("sessionCookie").addList("csrfHeader")));
			}
			if (method.getBeanType().equals(CsrfController.class)) {
				operation.setSecurity(List.of());
			}
			return operation;
		};
	}

}
