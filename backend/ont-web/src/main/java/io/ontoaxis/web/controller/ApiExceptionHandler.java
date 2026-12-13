package io.ontoaxis.web.controller;

import jakarta.validation.ConstraintViolationException;

import io.ontoaxis.web.web.BaseResponse;
import io.ontoaxis.core.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * 将业务校验、授权与持久层故障转换为安全 JSON 错误。
 * <p>
 * 不回显框架原始异常信息或 SQL，数据库日志只记录异常分类。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger logger = LoggerFactory.getLogger(ApiExceptionHandler.class);

	/**
	 * 构造不可缓存的最小错误响应。 返回已校验的业务错误。
	 * @param exception 受控业务异常
	 * @return 具有明确状态的业务提示
	 */
	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<BaseResponse> handleBusiness(BusinessException exception) {
		return error(exception.status(), exception.code(), exception.getMessage());
	}

	/**
	 * 将方法授权阶段的认证缺失映射为安全的未登录响应。
	 * @param exception Spring Security 认证异常
	 * @return 不泄漏内部认证信息的401响应
	 */
	@ExceptionHandler(AuthenticationException.class)
	public ResponseEntity<BaseResponse> handleAuthentication(AuthenticationException exception) {
		return error(401, "UNAUTHENTICATED", "当前登录状态无效，请重新登录。");
	}

	/**
	 * 将并发版本失败映射成可刷新的冲突，不输出实体或数据库细节。
	 * @param exception Spring持久层乐观锁异常
	 * @return 409冲突响应
	 */
	@ExceptionHandler(org.springframework.dao.OptimisticLockingFailureException.class)
	public ResponseEntity<BaseResponse> handleOptimisticConflict(
			org.springframework.dao.OptimisticLockingFailureException exception) {
		return error(409, "VERSION_CONFLICT", "数据已被其他操作修改，请刷新后重试。");
	}

	/**
	 * 隐藏内部授权细节并拒绝访问。
	 * @param exception 授权拒绝
	 * @return 不含内部权限信息的拒绝提示
	 */
	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<BaseResponse> handleForbidden(AccessDeniedException exception) {
		return error(403, "ACCESS_DENIED", "当前账户没有执行此操作的权限。");
	}

	/**
	 * 将参数绑定及校验失败转换为固定提示。
	 * @param exception 输入异常
	 * @return 固定的参数错误提示
	 */
	@ExceptionHandler({ BindException.class, ConstraintViolationException.class, IllegalArgumentException.class })
	public ResponseEntity<BaseResponse> handleValidation(Exception exception) {
		return error(400, "INVALID_REQUEST", "请求参数不正确，请检查后重试。");
	}

	/**
	 * 保留 Spring MVC 计算的状态及响应头，使用系统的安全响应体。
	 * @param exception 框架异常
	 * @param body 框架原始响应体
	 * @param headers 框架生成的响应头
	 * @param status 框架确定的HTTP状态
	 * @param request 当前请求
	 * @return 统一响应体和原始HTTP语义
	 */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		String message = switch (status.value()) {
			case 400 -> "请求参数不正确，请检查后重试。";
			case 404 -> "请求的资源不存在。";
			case 405 -> "请求方法不受支持。";
			case 409 -> "内容已变更或仍被引用，请刷新后重试。";
			default -> "请求未能完成。";
		};
		return super.handleExceptionInternal(exception, new BaseResponse(status.value(), message), headers, status,
				request);
	}

	/**
	 * 将数据库唯一性和引用冲突转换为可重试提示。
	 * @param exception 完整性冲突
	 * @return 不泄漏约束名称的冲突提示
	 */
	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<BaseResponse> handleConstraint(DataIntegrityViolationException exception) {
		logger.debug("管理写入约束冲突，分类={}", exception.getClass().getSimpleName());
		return error(409, "CONFLICT", "数据存在重复或引用冲突，请刷新后重试。");
	}

	/**
	 * 将持久层故障转换为服务不可用响应。
	 * @param exception 数据访问异常
	 * @return 不泄漏 SQL 的不可用提示
	 */
	@ExceptionHandler({ DataAccessException.class, org.jooq.exception.DataAccessException.class })
	public ResponseEntity<BaseResponse> handleStorage(Exception exception) {
		logger.error("管理持久化操作失败，分类={}", exception.getClass().getSimpleName());
		return error(503, "STORAGE_UNAVAILABLE", "暂时无法访问存储服务，请稍后重试。");
	}

	/**
	 * 未预期错误不泄漏内部信息，保持真实500状态。
	 * @param exception 未预期异常
	 * @return 安全基础错误响应
	 */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<BaseResponse> handleUnexpected(Exception exception) {
		logger.error("API处理失败，分类={}", exception.getClass().getSimpleName());
		return error(500, "INTERNAL_ERROR", "服务暂时无法完成请求，请稍后重试。");
	}

	/**
	 * @param status HTTP 状态
	 * @param code 稳定编码
	 * @param message 安全提示
	 * @return 禁止缓存的错误
	 */
	private ResponseEntity<BaseResponse> error(int status, String code, String message) {
		logger.debug("API请求未完成 status={} businessCode={}", status, code);
		return ResponseEntity.status(status).body(new BaseResponse(status, message));
	}

}
