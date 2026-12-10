package io.ontoaxis.app;

import io.ontoaxis.web.controller.ApiExceptionHandler;
import io.ontoaxis.core.exception.BusinessException;
import org.junit.jupiter.api.Test;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证管理错误保留业务状态并隔离底层敏感异常信息。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ApiExceptionHandlerTest {

	/**
	 * 乐观版本冲突保留真实HTTP状态与业务响应状态；缓存由MVC配置测试覆盖。
	 */
	@Test
	void exposesOnlyControlledBusinessErrors() {
		var response = new ApiExceptionHandler().handleBusiness(new BusinessException(409, "VERSION_CONFLICT", "请刷新"));
		assertThat(response.getStatusCode().value()).isEqualTo(409);
		assertThat(response.getBody().getCode()).isEqualTo(409);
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
		assertThat(conflict.getBody().getMsg()).doesNotContain("secret", "SQL", "token");
		assertThat(storage.getBody().getMsg()).doesNotContain("secret", "SQL", "token");
	}

	/** 原生方法授权抛出的认证缺失保留401，不回显认证异常原文。 */
	@Test
	void mapsNativeAuthenticationFailureToSafeUnauthorizedResponse() {
		var response = new ApiExceptionHandler().handleAuthentication(
				new org.springframework.security.authentication.AuthenticationCredentialsNotFoundException(
						"private token detail"));
		assertThat(response.getStatusCode().value()).isEqualTo(401);
		assertThat(response.getBody().getCode()).isEqualTo(401);
		assertThat(response.getBody().getMsg()).doesNotContain("private", "token");
	}

	/** JPA乐观并发失败返回409，不能泄漏数据库实体和内部信息。 */
	@Test
	void mapsOptimisticFailuresToSafeConflict() {
		var response = new ApiExceptionHandler().handleOptimisticConflict(
				new org.springframework.dao.OptimisticLockingFailureException("private entity and SQL"));
		assertThat(response.getStatusCode().value()).isEqualTo(409);
		assertThat(response.getBody().getCode()).isEqualTo(409);
		assertThat(response.getBody().getMsg()).doesNotContain("private", "SQL");
	}

}
