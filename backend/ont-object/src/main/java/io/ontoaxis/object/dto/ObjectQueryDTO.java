package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 按类型查询对象实例。
 *
 * @param search 跨可见属性搜索的关键字
 * @param filters 同时满足的属性条件
 * @param sort 排序属性，空串使用更新时间
 * @param descending 是否降序
 * @param page 分页参数，页码从一开始
 * @param pageSize 每页记录数
 * @param expression 同类型对象集合的后缀表达式，空列表表示不限定集合
 * @param keyword 在已有筛选范围内继续检索
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectQueryDTO(String search, List<ObjectFilterDTO> filters, String sort, boolean descending, int page,
		int pageSize, List<ObjectSetStepDTO> expression, String keyword) {
	/** 无集合运算的普通分页查询。 */
	public ObjectQueryDTO(String search, List<ObjectFilterDTO> filters, String sort, boolean descending, int page,
			int pageSize) {
		this(search, filters, sort, descending, page, pageSize, List.of(), "");
	}
}
