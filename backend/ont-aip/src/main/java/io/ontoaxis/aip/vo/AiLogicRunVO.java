package io.ontoaxis.aip.vo;

import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 运行 AI 函数。
 *
 * @param release 发布修订号，零为试跑
 * @param definition 仅试跑时提供
 * @param inputs 本次输入
 * @param requestId 可选请求标识，用于定位失败运行
 * @param confirmed 已确认依赖与数据外发
 * @param prepareCommit 是否为正式版生成可提交的预览
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "运行 AI 函数")
public record AiLogicRunVO(
		@NotNull @PositiveOrZero @Schema(description = "发布修订号，零为试跑",
				requiredMode = Schema.RequiredMode.REQUIRED) Long release,
		@Valid @Schema(description = "仅试跑时提供") AiLogicDefinitionVO definition,
		@NotNull @Size(max = 12) @Schema(description = "本次输入",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 64) String, @NotNull @Size(
						max = 2000) String> inputs,
		@NotNull @Schema(description = "已确认依赖与数据外发", requiredMode = Schema.RequiredMode.REQUIRED) Boolean confirmed,
		@Size(min = 36, max = 36) @Schema(description = "可选请求标识，不传则生成", format = "uuid") String requestId,
		@Schema(description = "生成正式版编辑预览凭据") Boolean prepareCommit) {
	@Override
	public String toString() {
		return "AiLogicRunVO[redacted]";
	}
}
