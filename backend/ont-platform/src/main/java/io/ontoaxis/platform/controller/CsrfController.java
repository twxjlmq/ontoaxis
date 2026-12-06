package io.ontoaxis.platform.controller;

import io.ontoaxis.platform.CsrfTokenView;
import io.ontoaxis.platform.web.DataResponse;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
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
@RestController
@RequestMapping("/api/session")
public class CsrfController {

	/**
	 * 触发框架生成 CSRF token。
	 * @param csrfToken 框架解析的当前 token
	 * @return 不可缓存的 token 和提交字段名
	 */
	@GetMapping("/csrf")
	public ResponseEntity<DataResponse<CsrfTokenView>> csrfToken(CsrfToken csrfToken) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(DataResponse.success(
					new CsrfTokenView(csrfToken.getToken(), csrfToken.getHeaderName(), csrfToken.getParameterName())));
	}

}
