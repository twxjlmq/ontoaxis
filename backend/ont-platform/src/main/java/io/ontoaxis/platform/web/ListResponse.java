package io.ontoaxis.platform.web;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 将统一data特化为只读列表，状态与数据字段均由父类维护。
 *
 * @param <T> 列表元素类型
 * @see DataResponse
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "包含列表数据的响应")
public final class ListResponse<T> extends DataResponse<List<T>> {

	/**
	 * 创建默认成功的列表快照。
	 * @param data 元素非空的业务列表
	 */
	public ListResponse(List<T> data) {
		super(List.copyOf(data));
	}

	/**
	 * 创建明确状态的列表快照。
	 * @param code 整型HTTP状态码
	 * @param msg 可公开提示
	 * @param data 元素非空的业务列表
	 */
	public ListResponse(int code, String msg, List<T> data) {
		super(code, msg, List.copyOf(data));
	}

	/**
	 * 创建集合成功响应。
	 * @param <T> 元素类型
	 * @param data 业务列表
	 * @return 继承统一字段及默认状态的列表响应
	 */
	public static <T> ListResponse<T> success(List<T> data) {
		return new ListResponse<>(data);
	}

}
