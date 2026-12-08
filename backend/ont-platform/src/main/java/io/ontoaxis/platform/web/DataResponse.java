package io.ontoaxis.platform.web;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 在基础状态上统一增加data字段，供对象、列表和分页响应复用。
 * <p>
 * 状态默认值由父类初始化；数据引用只读，任意业务对象的深度不可变性由其自身保证。
 * </p>
 *
 * @param <T> 数据类型
 * @see ListResponse
 * @see PageResponse
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "包含单个数据对象的响应")
public class DataResponse<T> extends BaseResponse {

	/** 响应数据引用。 */
	@Schema(description = "响应数据", requiredMode = Schema.RequiredMode.REQUIRED)
	private final T data;

	/**
	 * 使用父类默认成功状态创建数据响应。
	 * @param data 业务数据
	 */
	public DataResponse(T data) {
		super();
		this.data = data;
	}

	/**
	 * 创建明确状态的数据响应。
	 * @param code 整型HTTP状态码
	 * @param msg 可公开提示
	 * @param data 业务数据
	 */
	public DataResponse(int code, String msg, T data) {
		super(code, msg);
		this.data = data;
	}

	/**
	 * 读取统一数据字段，子类通过泛型特化而不重复保存字段。
	 * @return 业务数据
	 */
	public final T getData() {
		return this.data;
	}

	/**
	 * 创建单对象成功响应。
	 * @param <T> 数据类型
	 * @param data 业务数据
	 * @return 继承默认状态的数据响应
	 */
	public static <T> DataResponse<T> success(T data) {
		return new DataResponse<>(data);
	}

}
