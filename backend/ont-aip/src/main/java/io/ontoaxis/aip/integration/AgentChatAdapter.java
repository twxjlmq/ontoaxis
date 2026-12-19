package io.ontoaxis.aip.integration;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import io.ontoaxis.aip.dto.AgentDefinitionDTO;
import io.ontoaxis.llm.dto.ChatModelDTO;
import io.ontoaxis.llm.service.ChatModelGateway;
import org.springframework.stereotype.Component;

/**
 * 仅将助手已授权的模型与可调用工具交给通用会话接口，预先计算的上下文函数不参与工具选择。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class AgentChatAdapter implements AgentModelGateway {

	private final ChatModelGateway gateway;

	/**
	 * @param gateway 统一模型调用入口
	 */
	public AgentChatAdapter(ChatModelGateway gateway) {
		this.gateway = gateway;
	}

	@Override
	public Function<Map<String, String>, String> open(AgentDefinitionDTO definition, String instructions,
			boolean nativeTools) {
		return open(definition, instructions, nativeTools, null, null);
	}

	@Override
	public Function<Map<String, String>, String> open(AgentDefinitionDTO definition, String instructions,
			boolean nativeTools, Consumer<String> onText) {
		return open(definition, instructions, nativeTools, onText, null);
	}

	@Override
	public Function<Map<String, String>, String> open(AgentDefinitionDTO definition, String instructions,
			boolean nativeTools, Consumer<String> onText, BiConsumer<Integer, Integer> onUsage) {
		var names = definition.tools()
			.stream()
			.filter(tool -> !"CONTEXT_FUNCTION".equals(tool.kind()))
			.map(tool -> tool.name())
			.toList();
		var model = new ChatModelDTO(definition.providerId(), definition.providerVersion(), definition.model(),
				definition.temperature(), names);
		return gateway.open(model, instructions, nativeTools, onText, onUsage);
	}

}
