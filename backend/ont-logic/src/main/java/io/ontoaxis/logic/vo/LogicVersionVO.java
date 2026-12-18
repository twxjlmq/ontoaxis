package io.ontoaxis.logic.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 指定操作版本。
 *
 * @param version 当前工作定义版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "指定操作版本")
public record LogicVersionVO(@NotNull @Positive @Schema(description = "当前工作定义版本",
		requiredMode = Schema.RequiredMode.REQUIRED) Long version) {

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
