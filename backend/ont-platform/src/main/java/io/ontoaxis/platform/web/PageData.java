package io.ontoaxis.platform.web;

import java.util.List;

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
public record PageData<T>(List<T> items, long total, int page, int pageSize) {

	/** 固定当前页数据集合，保留分页及总数。 */
	public PageData {
		items = List.copyOf(items);
	}

}
