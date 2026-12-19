package io.ontoaxis.workshop.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopSeriesDTO;
import io.ontoaxis.workshop.enums.WorkshopAnalysisOperator;
import io.ontoaxis.workshop.enums.WorkshopAxis;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * XY 图附加度量。
 *
 * @param operator 聚合方法
 * @param measure 数值属性编码，计数时为空
 * @param axis 数值轴，省略时继承主图层
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "XY 图附加度量")
public record WorkshopSeriesVO(
		@NotNull @EnumValue(enumClass = WorkshopAnalysisOperator.class) @Schema(description = "聚合方法",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = WorkshopAnalysisOperator.class) String operator,
		@NotNull @Size(max = 128) @Schema(description = "数值属性编码，计数时为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String measure,
		@JsonInclude(JsonInclude.Include.NON_NULL) @EnumValue(enumClass = WorkshopAxis.class) @Schema(
				description = "数值轴，省略时继承图层设置", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				implementation = WorkshopAxis.class) String axis) {

	/**
	 * @param item XY 图附加度量快照
	 * @return 接口展示值
	 */
	public static WorkshopSeriesVO from(WorkshopSeriesDTO item) {
		return new WorkshopSeriesVO(item.operator(), item.measure(), item.axis());
	}

	/**
	 * @return 校验后的XY 图附加度量
	 */
	public WorkshopSeriesDTO toDTO() {
		return new WorkshopSeriesDTO(operator, measure, axis);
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
