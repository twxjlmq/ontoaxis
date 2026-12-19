package io.ontoaxis.workshop.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopLayerDTO;
import io.ontoaxis.workshop.enums.WorkshopAnalysisOperator;
import io.ontoaxis.workshop.enums.WorkshopAxis;
import io.ontoaxis.workshop.enums.WorkshopLayerDisplay;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "XY 图附加图层")
public record WorkshopLayerVO(
		@NotNull @Size(max = 64) @Schema(description = "图层配置名称，可为空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 64) @Schema(description = "来源对象集合",
				requiredMode = Schema.RequiredMode.REQUIRED) String source,
		@NotNull @Size(max = 2) @Schema(description = "横轴和可选分段属性",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 128) String> fields,
		@NotNull @EnumValue(enumClass = WorkshopAnalysisOperator.class) @Schema(description = "聚合方法",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = WorkshopAnalysisOperator.class) String operator,
		@NotNull @Size(max = 128) @Schema(description = "数值属性编码，计数时为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String measure,
		@NotNull @EnumValue(enumClass = WorkshopLayerDisplay.class) @Schema(description = "展示形式",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = WorkshopLayerDisplay.class) String display,
		@NotNull @EnumValue(enumClass = WorkshopAxis.class) @Schema(description = "数值轴",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = WorkshopAxis.class) String axis,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 64) @Schema(description = "接收选中条件的同类型对象集合",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String filterSource,
		@JsonInclude(JsonInclude.Include.NON_NULL) @Valid @Schema(description = "可选聚合函数，省略时按对象集合聚合",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) WorkshopLayerFunctionVO function) {

	/**
	 * @param item XY 图附加图层快照
	 * @return 接口展示值
	 */
	public static WorkshopLayerVO from(WorkshopLayerDTO item) {
		return new WorkshopLayerVO(item.name(), item.source(), item.fields(), item.operator(), item.measure(),
				item.display(), item.axis(), item.filterSource(), WorkshopLayerFunctionVO.from(item.function()));
	}

	/**
	 * @return 校验后的XY 图附加图层
	 */
	public WorkshopLayerDTO toDTO() {
		return new WorkshopLayerDTO(name, source, fields, operator, measure, display, axis, filterSource,
				function == null ? null : function.toDTO());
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
