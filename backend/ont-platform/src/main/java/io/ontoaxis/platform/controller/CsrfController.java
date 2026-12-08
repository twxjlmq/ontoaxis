package io.ontoaxis.platform.controller;

import io.ontoaxis.platform.CsrfTokenView;
import io.ontoaxis.platform.web.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 向同源浏览器提供会话关联的 CSRF token。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Tag(name = "csrf", description = "向同源浏览器提供会话关联的 CSRF token。")
@RestController
@RequestMapping("/api/session")
public class CsrfController {

	/**
	 * 触发框架生成 CSRF token。
	 * @param csrfToken 框架解析的当前 token
	 * @return 不可缓存的 token 和提交字段名
	 */
	@Operation(operationId = "csrfCsrfToken", summary = "触发框架生成 CSRF token。")
	@GetMapping("/csrf")
	public DataResponse<CsrfTokenView> csrfToken(@Parameter(hidden = true) CsrfToken csrfToken) {
		return DataResponse
			.success(new CsrfTokenView(csrfToken.getToken(), csrfToken.getHeaderName(), csrfToken.getParameterName()));
	}

}
