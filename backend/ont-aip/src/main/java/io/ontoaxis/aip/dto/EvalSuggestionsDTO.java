package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 仅供当前请求预览和挑选的草稿。
 *
 * @param cases 用例建议
 * @param metrics 评估器建议
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSuggestionsDTO(List<EvalCaseDTO> cases, List<EvalMetricDTO> metrics) {

	/** 固定输出顺序，确保预览与采纳的条目一致。 */
	public EvalSuggestionsDTO {
		cases = List.copyOf(cases);
		metrics = List.copyOf(metrics);
	}

	@Override
	public String toString() {
		return "EvalSuggestionsDTO[redacted]";
	}
}
