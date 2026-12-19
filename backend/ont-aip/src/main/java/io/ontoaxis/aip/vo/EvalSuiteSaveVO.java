package io.ontoaxis.aip.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 保存本人评估套件的完整修订。
 *
 * @param version 当前修订号，创建时为零
 * @param definition 套件定义
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSuiteSaveVO(
		@Schema(description = "当前修订号，创建时为零", requiredMode = Schema.RequiredMode.REQUIRED) @PositiveOrZero long version,
		@Schema(description = "套件定义",
				requiredMode = Schema.RequiredMode.REQUIRED) @Valid @NotNull EvalSuiteDefinitionVO definition) {

	@Override
	public String toString() {
		return "EvalSuiteSaveVO[redacted]";
	}
}
