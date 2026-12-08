package io.ontoaxis.platform.web;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 集中维护响应状态、公开提示及默认成功值，供所有数据响应继承。
 * <p>
 * 状态字段只读；HTTP状态仍由ResponseEntity设置，不能用响应体掩盖错误。
 * </p>
 *
 * @see DataResponse
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "基础响应，统一状态码与公开提示")
public class BaseResponse {

	/** 默认成功HTTP状态码。 */
	public static final int SUCCESS_CODE = 200;

	/** 默认公开成功提示。 */
	public static final String SUCCESS_MESSAGE = "成功";

	/** 整型HTTP状态码。 */
	@Schema(description = "HTTP 状态码", requiredMode = Schema.RequiredMode.REQUIRED)
	private final int code;

	/** 可公开的响应提示。 */
	@Schema(description = "可公开的响应提示", requiredMode = Schema.RequiredMode.REQUIRED)
	private final String msg;

	/** 使用统一默认值创建成功响应。 */
	public BaseResponse() {
		this(SUCCESS_CODE, SUCCESS_MESSAGE);
	}

	/**
	 * 创建明确状态的基础响应。
	 * @param code 整型HTTP状态码
	 * @param msg 可公开提示
	 */
	public BaseResponse(int code, String msg) {
		this.code = code;
		this.msg = msg;
	}

	/**
	 * 读取公共状态码，子类不重复声明或覆盖。
	 * @return 整型状态码
	 */
	public final int getCode() {
		return this.code;
	}

	/**
	 * 读取公开提示，子类不重复声明或覆盖。
	 * @return 公开提示
	 */
	public final String getMsg() {
		return this.msg;
	}

	/**
	 * 创建无数据成功响应。
	 * @return 只包含code/msg的结果
	 */
	public static BaseResponse success() {
		return new BaseResponse();
	}

}
