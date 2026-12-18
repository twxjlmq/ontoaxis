package io.ontoaxis.workshop.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopAnalysisDTO;
import io.ontoaxis.workshop.enums.WorkshopAnalysisOperator;
import io.ontoaxis.workshop.enums.WorkshopAnalysisDisplay;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 组件聚合设置。
 *
 * @param operator 聚合方法
 * @param measure 数值属性编码，计数时为空
 * @param display 展示形式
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
				implementation = WorkshopAnalysisDisplay.class) String display) {

	/**
	 * @param item 组件聚合设置快照
	 * @return 接口展示值
	 */
	public static WorkshopAnalysisVO from(WorkshopAnalysisDTO item) {
		return new WorkshopAnalysisVO(item.operator(), item.measure(), item.display());
	}

	/**
	 * @return 校验后的组件聚合设置
	 */
	public WorkshopAnalysisDTO toDTO() {
		return new WorkshopAnalysisDTO(operator, measure, display);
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
