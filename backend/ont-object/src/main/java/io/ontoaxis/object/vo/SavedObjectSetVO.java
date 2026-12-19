package io.ontoaxis.object.vo;

import java.util.List;

import io.ontoaxis.object.dto.ObjectFilterDTO;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 可在对象浏览器复用的集合条件。
 *
 * @param summary 目录摘要
 * @param query 经复核的查询
 * @param ids 固定集合当前有效成员
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "已保存对象集合")
public record SavedObjectSetVO(
		@Schema(description = "目录摘要", requiredMode = Schema.RequiredMode.REQUIRED) ObjectSetSummaryVO summary,
		@Schema(description = "经复核的查询，固定集合也包含成员限制", requiredMode = Schema.RequiredMode.REQUIRED) ObjectQueryVO query,
		@Schema(description = "固定集合当前有效成员", requiredMode = Schema.RequiredMode.REQUIRED) List<String> ids) {

	/**
	 * @param value 当前可用集合
	 * @return 包含全部筛选条件的接口视图
	 */
	public static SavedObjectSetVO from(SavedObjectSetDTO value) {
		var query = value.query();
		var steps = query.expression()
			.stream()
			.map(step -> new ObjectSetStepVO(step.operator().name(), step.search(), filters(step.filters()),
					step.ids()))
			.toList();
		return new SavedObjectSetVO(
				ObjectSetSummaryVO.from(value.summary()), new ObjectQueryVO(query.search(), filters(query.filters()),
						query.sort(), query.descending(), query.page(), query.pageSize(), steps, query.keyword()),
				value.ids());
	}

	/**
	 * @param filters 按可见属性复核的条件
	 * @return 保留多选值的筛选视图
	 */
	private static List<ObjectFilterVO> filters(List<ObjectFilterDTO> filters) {
		return filters.stream()
			.map(item -> new ObjectFilterVO(item.property(), item.operator(), item.value(), item.values()))
			.toList();
	}
}
