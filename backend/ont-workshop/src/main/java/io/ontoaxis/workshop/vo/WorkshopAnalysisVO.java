package io.ontoaxis.workshop.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.enums.WorkshopAnalysisOperator;
import io.ontoaxis.workshop.enums.WorkshopAnalysisDisplay;
import io.ontoaxis.workshop.enums.WorkshopAxis;
import io.ontoaxis.workshop.enums.WorkshopScale;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "组件聚合设置")
public record WorkshopAnalysisVO(
		@NotNull @EnumValue(enumClass = WorkshopAnalysisOperator.class) @Schema(description = "聚合方法",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = WorkshopAnalysisOperator.class) String operator,
		@NotNull @Size(max = 128) @Schema(description = "数值属性编码，计数时为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String measure,
		@NotNull @EnumValue(enumClass = WorkshopAnalysisDisplay.class) @Schema(description = "展示形式",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = WorkshopAnalysisDisplay.class) String display,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "接收图表选择条件的同类型对象集合",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String filterSource,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) @Size(max = 3) @Schema(description = "XY 图附加度量，与分系列属性互斥",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<@Valid @NotNull WorkshopSeriesVO> series,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "主图层名称",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String layerName,
		@JsonInclude(JsonInclude.Include.NON_NULL) @EnumValue(enumClass = WorkshopAxis.class) @Schema(
				description = "数值轴，省略时为左轴", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				implementation = WorkshopAxis.class) String axis,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "左轴标题",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String leftTitle,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "右轴标题",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String rightTitle,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) @Size(max = 3) @Schema(description = "附加图层，按显示顺序排列",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<@NotNull @Valid WorkshopLayerVO> layers,
		@JsonInclude(JsonInclude.Include.NON_NULL) @EnumValue(enumClass = WorkshopScale.class) @Schema(
				description = "左轴刻度，省略时为线性", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				implementation = WorkshopScale.class) String leftScale,
		@JsonInclude(JsonInclude.Include.NON_NULL) @EnumValue(enumClass = WorkshopScale.class) @Schema(
				description = "右轴刻度，省略时为线性", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				implementation = WorkshopScale.class) String rightScale,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Valid @Schema(description = "可选聚合函数，省略时按对象集合聚合",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) WorkshopLayerFunctionVO function) {

	/**
	 * @param item 组件聚合设置快照
	 * @return 接口展示值
	 */
	public static WorkshopAnalysisVO from(WorkshopAnalysisDTO item) {
		return new WorkshopAnalysisVO(item.operator(), item.measure(), item.display(), item.filterSource(),
				item.series().stream().map(WorkshopSeriesVO::from).toList(), item.layerName(), item.axis(),
				item.leftTitle(), item.rightTitle(), item.layers().stream().map(WorkshopLayerVO::from).toList(),
				item.leftScale(), item.rightScale(), WorkshopLayerFunctionVO.from(item.function()));
	}

	/**
	 * @return 校验后的组件聚合设置
	 */
	public WorkshopAnalysisDTO toDTO() {
		return new WorkshopAnalysisDTO(operator, measure, display, filterSource,
				series == null ? null : series.stream().map(WorkshopSeriesVO::toDTO).toList(), layerName, axis,
				leftTitle, rightTitle, layers == null ? null : layers.stream().map(WorkshopLayerVO::toDTO).toList(),
				leftScale, rightScale, function == null ? null : function.toDTO());
	}

	/**
	 * @param key 未知字段
	 * @param value 传入值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("应用配置包含未声明的字段");
	}

}
