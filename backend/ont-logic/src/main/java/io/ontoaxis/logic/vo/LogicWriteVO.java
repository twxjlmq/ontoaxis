package io.ontoaxis.logic.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * 保存函数工作定义。
 *
 * @param version 工作定义版本，创建时为零
 * @param definition 函数工作定义
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存函数工作定义")
public record LogicWriteVO(
		@NotNull @PositiveOrZero @Schema(description = "工作定义版本，创建时为零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Valid @Schema(description = "函数工作定义",
				requiredMode = Schema.RequiredMode.REQUIRED) LogicDefinitionVO definition) {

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
