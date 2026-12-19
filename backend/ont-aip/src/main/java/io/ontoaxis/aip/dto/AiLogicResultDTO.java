package io.ontoaxis.aip.dto;

import java.util.List;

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
public record AiLogicResultDTO(String value, List<AiLogicStepDTO> steps, String requestId, List<AiLogicEditDTO> edits,
		String commitToken) {
	/** 固定集合内容。 */
	public AiLogicResultDTO {
		steps = List.copyOf(steps);
		edits = List.copyOf(edits);
	}

	/**
	 * 不涉及本体操作的普通结果。
	 * @param value 输出内容
	 * @param steps 执行步骤
	 * @param requestId 请求标识
	 */
	public AiLogicResultDTO(String value, List<AiLogicStepDTO> steps, String requestId) {
		this(value, steps, requestId, List.of(), null);
	}

	@Override
	public String toString() {
		return "AiLogicResultDTO[redacted]";
	}
}
