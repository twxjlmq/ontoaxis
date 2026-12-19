package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.AgentEvalCaseDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 单条评估用例
 *
 * @param question 测试输入
 * @param expected 答复需要包含的文字
 * @param requiredTool 应出现的工具名称，留空不限
 * @param forbiddenTool 禁止的工具名称，留空不限
 * @param requireCitation 是否必须有来源
 * @param matchMode 文本检查类型，默认 CONTAINS
 * @param ignoreCase 精确匹配忽略大小写
 * @param ignoreWhitespace 精确匹配忽略空白
 * @param threshold 最大编辑距离或最小 ROUGE-1 F1
 * @param toolOrder 主动工具调用完整顺序
 * @param citationId 期望知识标识
 * @param citationPage 期望页码，零不限
 * @param grader 模型裁判或评估函数
 * @param source 固定的对象集合映射，手工用例为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "单条评估用例")
public record AgentEvalCaseVO(
		@Schema(description = "测试输入",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 2000) String question,
		@Schema(description = "答复需要包含的文字",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 1000) String expected,
		@Schema(description = "应出现的工具名称，留空不限",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 128) String requiredTool,
		@Schema(description = "禁止的工具名称，留空不限",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 128) String forbiddenTool,
		@Schema(description = "是否必须有来源", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean requireCitation,
		@Schema(description = "文本检查类型，默认 CONTAINS") @Size(max = 16) String matchMode,
		@Schema(description = "精确匹配忽略大小写") Boolean ignoreCase,
		@Schema(description = "精确匹配忽略空白") Boolean ignoreWhitespace,
		@Schema(description = "最大编辑距离或最小 ROUGE-1 F1") Double threshold,
		@Schema(description = "主动工具调用完整顺序") @Size(max = 10) List<@NotBlank @Size(max = 128) String> toolOrder,
		@Schema(description = "期望知识标识") @Size(max = 36) String citationId,
		@Schema(description = "期望页码，零不限") Integer citationPage,
		@Schema(description = "可选评估器配置") @jakarta.validation.Valid EvalGraderVO grader,
		@Schema(description = "对象集合样本映射") @jakarta.validation.Valid EvalSourceVO source) {

	/**
	 * @return 按原始大小写检查的用例
	 */
	public AgentEvalCaseDTO toDTO() {
		return new AgentEvalCaseDTO(question.strip(), matchMode == null ? expected.strip() : expected,
				requiredTool.strip(), forbiddenTool.strip(), requireCitation, matchMode, ignoreCase, ignoreWhitespace,
				threshold, toolOrder, citationId, citationPage, grader == null ? null : grader.toDTO(),
				source == null ? null : source.toDTO());
	}

	/**
	 * @param item 已验证的评估用例
	 * @return 当前保存的用例
	 */
	static AgentEvalCaseVO from(AgentEvalCaseDTO item) {
		return new AgentEvalCaseVO(item.question(), item.expected(), item.requiredTool(), item.forbiddenTool(),
				item.requireCitation(), item.matchMode(), item.ignoreCase(), item.ignoreWhitespace(), item.threshold(),
				item.toolOrder(), item.citationId(), item.citationPage(), EvalGraderVO.from(item.grader()),
				EvalSourceVO.from(item.source()));
	}

	@Override
	public String toString() {
		return "AgentEval[redacted]";
	}
}
