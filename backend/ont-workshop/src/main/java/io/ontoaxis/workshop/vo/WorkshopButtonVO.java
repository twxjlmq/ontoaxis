package io.ontoaxis.workshop.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopButtonDTO;
import io.ontoaxis.workshop.enums.WorkshopButtonStyle;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按钮组内的独立按钮。
 *
 * @param label 按钮文字
 * @param style 按钮外观
 * @param disabledWhen 禁用条件的布尔变量标识，无条件为空
 * @param events 点击时顺序执行的事件
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "按钮组内的独立按钮")
public record WorkshopButtonVO(
		@NotBlank @Size(max = 60) @Schema(description = "按钮文字",
				requiredMode = Schema.RequiredMode.REQUIRED) String label,
		@NotNull @EnumValue(enumClass = WorkshopButtonStyle.class) @Schema(description = "按钮外观",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = WorkshopButtonStyle.class) String style,
		@NotNull @Size(max = 64) @Schema(description = "禁用条件的布尔变量标识，无条件为空",
				requiredMode = Schema.RequiredMode.REQUIRED) String disabledWhen,
		@NotNull @Size(max = 20) @Schema(description = "点击时顺序执行的事件",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid WorkshopEventVO> events) {

	/**
	 * @param item 按钮组内的独立按钮快照
	 * @return 接口展示值
	 */
	public static WorkshopButtonVO from(WorkshopButtonDTO item) {
		return new WorkshopButtonVO(item.label(), item.style(), item.disabledWhen(),
				item.events().stream().map(WorkshopEventVO::from).toList());
	}

	/**
	 * @return 校验后的按钮组内的独立按钮
	 */
	public WorkshopButtonDTO toDTO() {
		return new WorkshopButtonDTO(label, style, disabledWhen, events.stream().map(WorkshopEventVO::toDTO).toList());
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
