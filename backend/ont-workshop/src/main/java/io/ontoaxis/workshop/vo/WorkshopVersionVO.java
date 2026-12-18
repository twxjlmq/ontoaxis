package io.ontoaxis.workshop.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 校验工作版本。
 *
 * @param version 当前工作版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "校验工作版本")
public record WorkshopVersionVO(
		@NotNull @Positive @Schema(description = "当前工作版本", requiredMode = Schema.RequiredMode.REQUIRED) Long version) {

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
