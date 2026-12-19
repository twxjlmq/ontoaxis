package io.ontoaxis.workshop.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 组件聚合设置。
 *
 * @param operator 聚合方法
 * @param measure 数值属性编码，计数时为空
 * @param display 展示形式
 * @param filterSource 接收图表选择条件的同类型对象集合
 * @param series XY 图附加度量，与分系列属性互斥
 * @param layerName 主图层名称
 * @param axis 主数值轴，省略时为左轴
 * @param leftTitle 左轴标题
 * @param rightTitle 右轴标题
 * @param layers 附加图层，按显示顺序排列
 * @param leftScale 左轴刻度，省略时为线性
 * @param rightScale 右轴刻度，省略时为线性
 * @param function 可选聚合函数，省略时按对象集合聚合
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopAnalysisDTO(String operator, String measure, String display,
		@JsonInclude(JsonInclude.Include.NON_NULL) String filterSource,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) List<WorkshopSeriesDTO> series,
		@JsonInclude(JsonInclude.Include.NON_NULL) String layerName,
		@JsonInclude(JsonInclude.Include.NON_NULL) String axis,
		@JsonInclude(JsonInclude.Include.NON_NULL) String leftTitle,
		@JsonInclude(JsonInclude.Include.NON_NULL) String rightTitle,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) List<WorkshopLayerDTO> layers,
		@JsonInclude(JsonInclude.Include.NON_NULL) String leftScale,
		@JsonInclude(JsonInclude.Include.NON_NULL) String rightScale,
		@JsonInclude(JsonInclude.Include.NON_NULL) WorkshopLayerFunctionDTO function) {

	/**
	 * 固定附加度量顺序，兼容单系列图表。
	 */
	public WorkshopAnalysisDTO {
		series = series == null ? List.of() : List.copyOf(series);
		layers = layers == null ? List.of() : List.copyOf(layers);
	}

	/**
	 * 沿用未配置扩展选项的组件定义。
	 * @param operator 聚合方法
	 * @param measure 数值属性编码，计数时为空
	 * @param display 展示形式
	 */
	public WorkshopAnalysisDTO(String operator, String measure, String display) {
		this(operator, measure, display, null, null, null, null, null, null, null, null, null, null);
	}

}
