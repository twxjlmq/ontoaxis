package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 助手配置。
 *
 * @param name 名称
 * @param description 说明
 * @param avatar 头像符号
 * @param instructions 系统指令
 * @param placeholder 输入提示
 * @param temperature 温度
 * @param providerId 模型提供商标识
 * @param providerVersion 模型提供商版本
 * @param model 模型标识
 * @param starters 起始问题
 * @param references 知识引用
 * @param variables 应用状态变量
 * @param tools 允许的工具
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentDefinitionDTO(String name, String description, String avatar, String instructions,
		String placeholder, Double temperature, String providerId, Long providerVersion, String model,
		List<String> starters, List<ChatReferenceDTO> references, List<AgentVariableDTO> variables,
		List<AgentToolDTO> tools) {
	/** 固定已经检验的集合，避免执行前被修改。 */
	public AgentDefinitionDTO {
		starters = List.copyOf(starters);
		references = List.copyOf(references);
		variables = List.copyOf(variables);
		tools = List.copyOf(tools);
	}

	@Override
	public String toString() {
		return "AgentDefinitionDTO[redacted]";
	}
}
