package io.ontoaxis.automation.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 指定自动化工作版本。
 *
 * @param version 当前工作版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "指定自动化工作版本")
public record AutomationVersionVO(
		@NotNull @Positive @Schema(description = "当前工作版本", requiredMode = Schema.RequiredMode.REQUIRED) Long version) {

	/**
	 * @param key 未声明的字段
	 * @param value 拒绝额外的执行身份或调度参数
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("自动化请求包含未声明的字段");
	}

}
