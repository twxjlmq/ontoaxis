package io.ontoaxis.core.pagination;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。
 *
 * @param <T> 元素类型
 * @param items 当前页数据
 * @param total 匹配总数
 * @param page 页码，从1开始
 * @param pageSize 每页数量
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。")
public record PageData<T>(@Schema(description = "当前页数据", requiredMode = Schema.RequiredMode.REQUIRED) List<T> items,
		@Schema(description = "匹配总数", requiredMode = Schema.RequiredMode.REQUIRED) long total,
		@Schema(description = "页码，从1开始", requiredMode = Schema.RequiredMode.REQUIRED) int page,
		@Schema(description = "每页数量", requiredMode = Schema.RequiredMode.REQUIRED) int pageSize) {

	/** 固定当前页数据集合，保留分页及总数。 */
	public PageData {
		items = List.copyOf(items);
	}

}
