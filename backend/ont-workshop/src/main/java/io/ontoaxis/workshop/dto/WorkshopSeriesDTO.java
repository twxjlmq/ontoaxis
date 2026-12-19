package io.ontoaxis.workshop.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * XY 图附加度量。
 *
 * @param operator 聚合方法
 * @param measure 数值属性编码，计数时为空
 * @param axis 数值轴，省略时继承主图层
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopSeriesDTO(String operator, String measure,
		@JsonInclude(JsonInclude.Include.NON_NULL) String axis) {

	/**
	 * @param operator 聚合方法
	 * @param measure 数值属性编码，计数时为空
	 */
	public WorkshopSeriesDTO(String operator, String measure) {
		this(operator, measure, null);
	}

}
