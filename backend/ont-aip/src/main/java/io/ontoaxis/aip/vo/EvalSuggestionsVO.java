package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.EvalCaseDTO;
import io.ontoaxis.aip.dto.EvalMetricDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * AI 生成的待审核评估内容。
 *
 * @param cases 用例建议
 * @param metrics 评估器建议
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "待审核的评估建议")
public record EvalSuggestionsVO(
		@Schema(description = "用例建议", requiredMode = Schema.RequiredMode.REQUIRED) List<EvalCaseDTO> cases,
		@Schema(description = "评估器建议", requiredMode = Schema.RequiredMode.REQUIRED) List<EvalMetricDTO> metrics) {

	@Override
	public String toString() {
		return "EvalSuggestionsVO[redacted]";
	}
}
