package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 保存评估集
 *
 * @param version 评估集版本
 * @param release 设定用例时的发布版
 * @param name 评估集名称
 * @param cases 用例列表
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存评估集")
public record AiLogicEvalSaveVO(
		@Schema(description = "评估集版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long version,
		@Schema(description = "评估目标发布版", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Positive Long release,
		@Schema(description = "评估集名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100) String name,
		@Schema(description = "用例列表", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(min = 1,
				max = 8) List<@NotNull @Valid AiLogicEvalCaseVO> cases) {
	@Override
	public String toString() {
		return "AiLogicEval[redacted]";
	}
}
