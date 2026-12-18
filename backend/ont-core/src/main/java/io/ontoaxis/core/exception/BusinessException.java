package io.ontoaxis.core.exception;

/**
 * 携带受控业务错误编码和安全提示，避免泄漏数据库与身份协议细节。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class BusinessException extends RuntimeException {

	private final int status;

	private final String code;

	/**
	 * 创建可公开的业务失败。
	 * @param status 对外 HTTP 错误状态，包含受控的服务不可用状态
	 * @param code 稳定错误编码
	 * @param message 不含敏感信息的中文提示
	 */
	public BusinessException(int status, String code, String message) {
		super(message);
		if (status < 400 || status > 599 || code == null || !code.matches("[A-Z][A-Z0-9_]{0,63}")) {
			throw new IllegalArgumentException("业务错误必须使用受控错误状态和编码");
		}
		this.status = status;
		this.code = code;
	}

	/**
	 * 转换失败时保留内部原因，对外仍只返回受控提示。
	 * @param status 对外 HTTP 错误状态
	 * @param code 稳定错误编码
	 * @param message 可公开的中文提示
	 * @param cause 原始异常，无底层异常时为 null
	 */
	public BusinessException(int status, String code, String message, Throwable cause) {
		this(status, code, message);
		initCause(cause);
	}

	/**
	 * @return HTTP 错误状态
	 */
	public int status() {
		return this.status;
	}

	/**
	 * @return 稳定业务编码
	 */
	public String code() {
		return this.code;
	}

}
