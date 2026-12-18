package io.ontoaxis.workshop.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 保存工作定义。
 *
 * @param version 新增为零，更新为当前工作版本
 * @param definition 应用定义
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存工作定义")
public record WorkshopWriteVO(
		@NotNull @PositiveOrZero @Schema(description = "新增为零，更新为当前工作版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Valid @Schema(description = "应用定义",
				requiredMode = Schema.RequiredMode.REQUIRED) WorkshopDefinitionVO definition) {

	/**
	 * 拒绝未声明的额外配置。
	 * @param key 未知字段
	 * @param value 传入值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("应用配置包含未声明的字段");
	}

}
