package io.ontoaxis.aip.dto;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 一条用例的隔离场景定义，可使用合成样本或本体动作。
 *
 * @param setup 有序的准备操作
 * @param inputs 用例列名与准备后合成对象属性路径的映射
 * @param expected 目标应产生的有序变更
 * @param mode ONTOLOGY 表示在真实本体上模拟动作，省略使用合成场景
 * @param preparation 可选的动作准备函数
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "用例隔离场景，支持合成样本及本体动作")
public record EvalScenarioDTO(
		@Schema(description = "场景准备步骤", requiredMode = Schema.RequiredMode.REQUIRED) List<EvalScenarioEditDTO> setup,
		@Schema(description = "用例列名到合成属性路径的映射", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> inputs,
		@Schema(description = "预期变更序列", requiredMode = Schema.RequiredMode.REQUIRED) List<EvalScenarioEditDTO> expected,
		@Schema(description = "场景模式，ONTOLOGY 使用本体动作，默认合成场景") String mode,
		@Schema(description = "仅本体模拟支持的前置准备函数") EvalPreparationDTO preparation) {
	/** 未配置准备函数的场景。 */
	public EvalScenarioDTO(List<EvalScenarioEditDTO> setup, Map<String, String> inputs,
			List<EvalScenarioEditDTO> expected, String mode) {
		this(setup, inputs, expected, mode, null);
	}

	/** 构造合成场景。 */
	public EvalScenarioDTO(List<EvalScenarioEditDTO> setup, Map<String, String> inputs,
			List<EvalScenarioEditDTO> expected) {
		this(setup, inputs, expected, null);
	}

	/** 固定准备步骤、输入绑定和断言，避免多个目标间共享可写数据。 */
	public EvalScenarioDTO {
		setup = List.copyOf(setup);
		inputs = Map.copyOf(inputs);
		expected = List.copyOf(expected);
	}

	@Override
	public String toString() {
		return "EvalScenarioDTO[redacted]";
	}

}
