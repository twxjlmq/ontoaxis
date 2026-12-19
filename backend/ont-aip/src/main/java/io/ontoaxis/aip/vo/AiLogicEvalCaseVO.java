package io.ontoaxis.aip.vo;

import java.util.Map;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.ontoaxis.aip.dto.AiLogicEvalCaseDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 固定输入与单个评估目标，空块名代表最终输出。
 *
 * @param name 用例名称
 * @param inputs 函数输入
 * @param block 要检查的步骤名
 * @param expected 预期输出或正则
 * @param matchMode 匹配方式
 * @param ignoreCase 精确匹配忽略大小写
 * @param ignoreWhitespace 精确匹配忽略空白
 * @param threshold 距离上限或 F1 下限
 * @param grader 模型裁判或评估函数
 * @param source 固定的对象集合映射，手工用例为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "AI 函数评估用例")
public record AiLogicEvalCaseVO(
		@Schema(description = "用例名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100) String name,
		@Schema(description = "已声明的函数输入", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(
				max = 12) Map<@NotBlank @Size(max = 64) String, @NotNull @Size(max = 2000) String> inputs,
		@Schema(description = "中间步骤，留空检查最终输出") @Size(max = 64) String block,
		@Schema(description = "预期输出",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 1000) String expected,
		@Schema(description = "匹配方式，默认 EXACT") @Size(max = 16) String matchMode,
		@Schema(description = "忽略大小写") Boolean ignoreCase, @Schema(description = "忽略空白") Boolean ignoreWhitespace,
		@Schema(description = "编辑距离上限或 F1 下限") Double threshold,
		@Schema(description = "可选评估器配置") @jakarta.validation.Valid EvalGraderVO grader,
		@Schema(description = "对象集合样本映射") @jakarta.validation.Valid EvalSourceVO source) {
	/**
	 * @return 保存用例
	 */
	public AiLogicEvalCaseDTO toDTO() {
		return new AiLogicEvalCaseDTO(name.strip(), inputs, block, expected, matchMode, ignoreCase, ignoreWhitespace,
				threshold, grader == null ? null : grader.toDTO(), source == null ? null : source.toDTO());
	}

	/**
	 * @param item 已保存用例
	 * @return 用例视图
	 */
	static AiLogicEvalCaseVO from(AiLogicEvalCaseDTO item) {
		return new AiLogicEvalCaseVO(item.name(), item.inputs(), item.block(), item.expected(), item.matchMode(),
				item.ignoreCase(), item.ignoreWhitespace(), item.threshold(), EvalGraderVO.from(item.grader()),
				EvalSourceVO.from(item.source()));
	}

	@Override
	public String toString() {
		return "AiLogicEvalCaseVO[redacted]";
	}
}
