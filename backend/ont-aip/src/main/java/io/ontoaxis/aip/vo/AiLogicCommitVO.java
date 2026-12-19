package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 确认已预览的正式版编辑。
 *
 * @param release 发布修订
 * @param requestId 预览请求标识
 * @param commitToken 一次性预览凭据
 * @param confirmed 已明确确认提交
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "正式版编辑确认")
public record AiLogicCommitVO(
		@Schema(description = "发布修订", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Positive Long release,
		@Schema(description = "预览请求标识", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(min = 36,
				max = 36) String requestId,
		@Schema(description = "一次性预览凭据", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(min = 36,
				max = 36) String commitToken,
		@Schema(description = "已明确确认提交", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean confirmed) {

	@Override
	public String toString() {
		return "AiLogicCommitVO[redacted]";
	}
}
