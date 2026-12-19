package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.AiLogicResultDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * AI 函数运行结果。
 *
 * @param value 返回值
 * @param steps 调试步骤
 * @param requestId 调用请求标识
 * @param edits 拟议本体变更
 * @param commitToken 一次性确认凭据，仅显式申请时提供
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "AI 函数运行结果")
public record AiLogicResultVO(@Schema(description = "返回值", requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@Schema(description = "调试步骤", requiredMode = Schema.RequiredMode.REQUIRED) List<AiLogicStepVO> steps,
		@Schema(description = "调用请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Schema(description = "拟议本体变更", requiredMode = Schema.RequiredMode.REQUIRED) List<AiLogicEditVO> edits,
		@Schema(description = "确认时提交的一次性凭据") String commitToken) {

	/**
	 * @param item AI 函数运行结果
	 * @return 接口视图
	 */
	public static AiLogicResultVO from(AiLogicResultDTO item) {
		return new AiLogicResultVO(item.value(), item.steps().stream().map(AiLogicStepVO::from).toList(),
				item.requestId(), item.edits().stream().map(AiLogicEditVO::from).toList(), item.commitToken());
	}

	@Override
	public String toString() {
		return "AiLogicResultVO[redacted]";
	}
}
