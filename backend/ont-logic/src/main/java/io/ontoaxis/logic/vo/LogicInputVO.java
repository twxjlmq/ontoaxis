package io.ontoaxis.logic.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.enums.LogicValueType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 函数输入。
 *
 * @param name 输入名称
 * @param type 输入类型
 * @param description 输入说明
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "函数输入")
public record LogicInputVO(
		@NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,63}") @Schema(description = "输入名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @EnumValue(enumClass = LogicValueType.class) @Schema(description = "输入类型",
				requiredMode = Schema.RequiredMode.REQUIRED, implementation = LogicValueType.class) String type,
		@NotNull @Size(max = 1000) @Schema(description = "输入说明",
				requiredMode = Schema.RequiredMode.REQUIRED) String description) {

	/**
	 * @param source 函数服务返回的数据
	 * @return 函数输入视图
	 */
	public static LogicInputVO from(LogicInputDTO source) {
		return new LogicInputVO(source.name(), source.type(), source.description());
	}

	/**
	 * @return 函数服务使用的函数输入
	 */
	public LogicInputDTO toDTO() {
		return new LogicInputDTO(this.name, this.type, this.description);
	}

	/**
	 * 拒绝未声明字段，避免调用方误传身份或执行选项。
	 * @param key 字段名
	 * @param value 字段值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("函数请求包含未声明的字段");
	}

}
