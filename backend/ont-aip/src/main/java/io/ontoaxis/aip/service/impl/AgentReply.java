package io.ontoaxis.aip.service.impl;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 仅接受单个结构化调用。普通回答不扫描代码块，防止示例被当成工具请求。
 *
 * @param answer 最终文本
 * @param tool 已声明工具的名称
 * @param arguments 待核对的标量参数
 * @author 乌草坡
 * @since 0.1.0
 */
record AgentReply(String answer, String tool, Map<String, String> arguments) {

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
		.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
		.build();

	/** 无可调用工具时保留模型返回的 JSON 正文。 */
	static AgentReply parse(String value, boolean tools) {
		if (value == null || value.isBlank() || value.length() > 16384 || value.indexOf(0) >= 0)
			throw invalid();
		String text = value.strip();
		if (!tools || !text.startsWith("{"))
			return answer(text);
		JsonNode message;
		try {
			message = JSON.readTree(text);
		}
		catch (RuntimeException failure) {
			throw invalid();
		}
		if (message.size() == 1 && message.path("answer").isString())
			return answer(message.path("answer").asString());
		if (!message.propertyNames().equals(Set.of("tool", "arguments")) || !message.path("tool").isString())
			throw invalid();
		JsonNode args = message.path("arguments");
		if (!args.isObject() || args.size() > 24)
			throw invalid();
		Map<String, String> values = new LinkedHashMap<>();
		args.properties().forEach(entry -> {
			String name = entry.getKey();
			JsonNode item = entry.getValue();
			if (name.isBlank() || name.length() > 64 || name.indexOf(0) >= 0 || !item.isString()
					|| item.asString().length() > 2000 || item.asString().indexOf(0) >= 0)
				throw invalid();
			values.put(name, item.asString());
		});
		String tool = message.path("tool").asString();
		if (tool.isBlank())
			throw invalid();
		return new AgentReply("", tool, Map.copyOf(values));
	}

	private static AgentReply answer(String value) {
		if (value.isBlank() || value.indexOf(0) >= 0 || value.length() > 8192)
			throw invalid();
		return new AgentReply(value, "", Map.of());
	}

	static BusinessException invalid() {
		return new BusinessException(422, "AGENT_REPLY", "模型答复或工具参数不符合当前助手的约定");
	}

	@Override
	public String toString() {
		return "AgentReply[redacted]";
	}
}
