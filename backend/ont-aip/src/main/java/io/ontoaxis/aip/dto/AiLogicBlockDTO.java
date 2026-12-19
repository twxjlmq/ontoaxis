package io.ontoaxis.aip.dto;

import java.util.Map;

/**
 * AI 函数步骤。
 *
 * @param name 变量名
 * @param kind 步骤类型
 * @param prompt 指令、常量或比较文本
 * @param resourceId 依赖资源标识
 * @param version 依赖版本
 * @param model 模型名称
 * @param bindings 参数到变量的绑定
 * @param sets 集合输入名到固定集合版本的映射
 * @author 乌草坡
 * @since 0.1.0
 */
public record AiLogicBlockDTO(String name, String kind, String prompt, String resourceId, long version, String model,
		Map<String, String> bindings, Map<String, AiLogicSetDTO> sets) {
	/** 无集合入参的既有步骤。 */
	public AiLogicBlockDTO(String name, String kind, String prompt, String resourceId, long version, String model,
			Map<String, String> bindings) {
		this(name, kind, prompt, resourceId, version, model, bindings, Map.of());
	}

	/** 固定集合内容。 */
	public AiLogicBlockDTO {
		bindings = Map.copyOf(bindings);
		sets = sets == null ? Map.of() : Map.copyOf(sets);
	}

	@Override
	public String toString() {
		return "AiLogicBlockDTO[redacted]";
	}
}
