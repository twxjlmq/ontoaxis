package io.ontoaxis.workshop.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * XY 图附加图层。
 *
 * @param name 图层配置名称，可为空串
 * @param source 来源对象集合
 * @param fields 横轴和可选分段属性
 * @param operator 聚合方法
 * @param measure 数值属性编码，计数时为空
 * @param display 展示形式
 * @param axis 数值轴
 * @param filterSource 接收选中条件的同类型对象集合
 * @param function 可选聚合函数，省略时按对象集合聚合
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopLayerDTO(String name, String source, List<String> fields, String operator, String measure,
		String display, String axis, @JsonInclude(JsonInclude.Include.NON_NULL) String filterSource,
		@JsonInclude(JsonInclude.Include.NON_NULL) WorkshopLayerFunctionDTO function) {

	/** 固定图层的属性顺序。 */
	public WorkshopLayerDTO {
		fields = List.copyOf(fields);
	}

}
