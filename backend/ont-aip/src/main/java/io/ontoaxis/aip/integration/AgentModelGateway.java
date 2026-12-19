package io.ontoaxis.aip.integration;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import io.ontoaxis.aip.dto.AgentDefinitionDTO;

/**
 * 带工具协议与温度的问答调用。所有轮次共享一个调用期限。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@FunctionalInterface
public interface AgentModelGateway {

	/**
	 * @param definition 已验权的助手快照
	 * @param instructions 最终系统指令
	 * @param nativeTools 是否使用原生协议
	 * @return 本轮已获许可的模型会话
	 */
	Function<Map<String, String>, String> open(AgentDefinitionDTO definition, String instructions, boolean nativeTools);

	/**
	 * @param definition 已验权的助手快照
	 * @param instructions 最终系统指令
	 * @param nativeTools 是否使用原生协议
	 * @param onText 仅转发供应商实际返回的文本增量，不分割完整回答
	 * @return 单轮共享预算的模型调用，未实现流式协议时仍返回完整结果
	 */
	default Function<Map<String, String>, String> open(AgentDefinitionDTO definition, String instructions,
			boolean nativeTools, Consumer<String> onText) {
		return open(definition, instructions, nativeTools);
	}

	/**
	 * @param definition 已验权的助手快照
	 * @param instructions 最终系统指令
	 * @param nativeTools 是否使用原生协议
	 * @param onText 文本增量接收者，完整答复时为空
	 * @param onUsage 供应商实际报告的输入、输出 Token 计数，缺失的计数为空
	 * @return 共享预算的模型调用，不支持计量的实现不触发回调
	 */
	default Function<Map<String, String>, String> open(AgentDefinitionDTO definition, String instructions,
			boolean nativeTools, Consumer<String> onText, BiConsumer<Integer, Integer> onUsage) {
		return open(definition, instructions, nativeTools, onText);
	}

}
