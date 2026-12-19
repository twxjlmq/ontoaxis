package io.ontoaxis.aip.vo;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.ontoaxis.aip.dto.ChatAskDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 当前问题与授权范围。
 *
 * @param version 会话版本
 * @param question 当前问题
 * @param keyword 检索词，空串按问题检索，模型模式禁用
 * @param references 显式选择的已发布知识
 * @param providerId 模型提供商标识，空串表示本地检索
 * @param providerVersion 配置版本，本地检索传零
 * @param model 模型名称，本地检索传空串
 * @param confirmed 本次明确同意提交给所选模型
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "当前问题与授权范围")
public record ChatAskVO(
		@NotNull @Positive @Schema(description = "会话版本", requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotBlank @Size(max = 2000) @Schema(description = "当前问题",
				requiredMode = Schema.RequiredMode.REQUIRED) String question,
		@NotNull @Size(max = 128) @Schema(description = "检索词，空串按问题检索，模型模式禁用",
				requiredMode = Schema.RequiredMode.REQUIRED) String keyword,
		@NotNull @Size(max = 3) @Schema(description = "显式选择的已发布知识",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid ChatReferenceVO> references,
		@NotNull @Size(max = 64) @Schema(description = "模型提供商标识，空串表示本地检索",
				requiredMode = Schema.RequiredMode.REQUIRED) String providerId,
		@NotNull @PositiveOrZero @Schema(description = "配置版本，本地检索传零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long providerVersion,
		@NotNull @Size(max = 128) @Schema(description = "模型名称，本地检索传空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@NotNull @Schema(description = "本次明确同意提交给所选模型",
				requiredMode = Schema.RequiredMode.REQUIRED) Boolean confirmed) {

	/**
	 * @return 业务服务使用的当前问题与授权范围
	 */
	public ChatAskDTO toDTO() {
		return new ChatAskDTO(version, question, keyword, references.stream().map(ChatReferenceVO::toDTO).toList(),
				providerId, providerVersion, model, confirmed);
	}

	@Override
	public String toString() {
		return "ChatAskVO[redacted]";
	}
}
