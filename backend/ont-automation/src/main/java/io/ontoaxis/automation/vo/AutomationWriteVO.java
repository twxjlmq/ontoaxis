package io.ontoaxis.automation.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 保存自动化工作定义。
 *
 * @param version 创建时为零，修改时指定当前工作版本
 * @param definition 当前工作定义
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存自动化工作定义")
public record AutomationWriteVO(
		@NotNull @PositiveOrZero @Schema(description = "创建时为零，修改时指定当前工作版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@Valid @NotNull @Schema(description = "当前工作定义",
				requiredMode = Schema.RequiredMode.REQUIRED) AutomationDefinitionVO definition) {

	/**
	 * @param key 未声明的字段
	 * @param value 拒绝额外的执行身份或调度参数
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("自动化请求包含未声明的字段");
	}

}
