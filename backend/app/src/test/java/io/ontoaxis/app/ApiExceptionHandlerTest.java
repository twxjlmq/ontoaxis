package io.ontoaxis.app;

import io.ontoaxis.platform.controller.ApiExceptionHandler;
import io.ontoaxis.platform.web.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataAccessResourceFailureException;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证管理错误保留业务状态并隔离底层敏感异常信息。
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
class ApiExceptionHandlerTest {

	/**
	 * 乐观版本冲突返回固定编码和禁止缓存标记。
	 */
	@Test
	void exposesOnlyControlledBusinessErrors() {
		var response = new ApiExceptionHandler().handleBusiness(new BusinessException(409, "VERSION_CONFLICT", "请刷新"));
		assertThat(response.getStatusCode().value()).isEqualTo(409);
		assertThat(response.getBody().code()).isEqualTo("VERSION_CONFLICT");
		assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
		var unavailable = new ApiExceptionHandler()
			.handleBusiness(new BusinessException(503, "MENU_UNAVAILABLE", "请配置业务数据库"));
		assertThat(unavailable.getStatusCode().value()).isEqualTo(503);
	}

	/**
	 * SQL、绑定值及约束名称不能进入 API 响应。
	 */
	@Test
	void hidesSqlAndDatabaseMessages() {
		var handler = new ApiExceptionHandler();
		var conflict = handler.handleConstraint(new DataIntegrityViolationException("secret SQL and token"));
		var storage = handler.handleStorage(new DataAccessResourceFailureException("secret SQL and token"));
		assertThat(conflict.getStatusCode().value()).isEqualTo(409);
		assertThat(storage.getStatusCode().value()).isEqualTo(503);
		assertThat(conflict.getBody().message()).doesNotContain("secret", "SQL", "token");
		assertThat(storage.getBody().message()).doesNotContain("secret", "SQL", "token");
	}

}
