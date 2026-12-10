package io.ontoaxis.web.web;

import io.ontoaxis.core.pagination.PageData;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 将统一data特化为分页数据，分页元数据由{@link PageData}维护。
 *
 * @param <T> 分页元素类型
 * @see DataResponse
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "包含分页数据的响应")
public final class PageResponse<T> extends DataResponse<PageData<T>> {

	/**
	 * 使用父类默认成功状态创建分页响应。
	 * @param data 完整分页结果
	 */
	public PageResponse(PageData<T> data) {
		super(data);
	}

	/**
	 * 创建明确状态的分页响应。
	 * @param code 整型HTTP状态码
	 * @param msg 可公开提示
	 * @param data 完整分页结果
	 */
	public PageResponse(int code, String msg, PageData<T> data) {
		super(code, msg, data);
	}

	/**
	 * 从用例结果和已验证请求构建分页响应，不复制状态默认值。
	 * @param <T> 元素类型
	 * @param items 当前页数据
	 * @param total 匹配总数
	 * @param pageRequest 已验证分页请求
	 * @return 继承统一字段的分页响应
	 */
	public static <T> PageResponse<T> success(List<T> items, long total, PageRequest pageRequest) {
		return new PageResponse<>(new PageData<>(items, total, pageRequest.getPage(), pageRequest.getPageSize()));
	}

}
