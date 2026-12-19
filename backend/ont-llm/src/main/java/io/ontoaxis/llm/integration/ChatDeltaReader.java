package io.ontoaxis.llm.integration;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ProtocolException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 单次 Chat Completions 事件流。只转发正文，原生工具参数在完整收到结束标记后交给业务服务校验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ChatDeltaReader {

	private static final int MAX_BYTES = 512 * 1024;

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
		.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
		.build();

	private final Consumer<String> onText;

	private final boolean nativeTools;

	private final StringBuilder text = new StringBuilder();

	private final StringBuilder name = new StringBuilder();

	private final StringBuilder arguments = new StringBuilder();

	private String finish;

	private JsonNode usage;

	private boolean tool;

	/**
	 * @param onText 原始增量接收者
	 * @param nativeTools 是否允许单次原生工具意图
	 */
	ChatDeltaReader(Consumer<String> onText, boolean nativeTools) {
		this.onText = onText;
		this.nativeTools = nativeTools;
	}

	/**
	 * @param input 调用端负责关闭的 HTTP 实体
	 * @return 与非流接口相同的单个选择结果
	 * @throws IOException 断流、超限或不符合已协商的协议
	 */
	JsonNode read(InputStream input) throws IOException {
		var data = new StringBuilder();
		var stream = new BufferedInputStream(input);
		var line = new ByteArrayOutputStream();
		boolean cr = false;
		for (int i = 0; i < MAX_BYTES; i++) {
			int next = stream.read();
			if (next < 0)
				throw invalid();
			if (next != '\n' && next != '\r') {
				cr = false;
				line.write(next);
				continue;
			}
			if (cr && next == '\n') {
				cr = false;
				continue;
			}
			cr = next == '\r';
			String field = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(line.toByteArray())).toString();
			line.reset();
			if (field.startsWith("\ufeff"))
				field = field.substring(1);
			if (field.startsWith("data:")) {
				if (!data.isEmpty())
					data.append('\n');
				data.append(field.substring(5).stripLeading());
			}
			else if (field.isEmpty() && !data.isEmpty()) {
				if (Thread.currentThread().isInterrupted())
					throw invalid();
				if ("[DONE]".contentEquals(data))
					return assembleCompletion();
				delta(JSON.readTree(data.toString()));
				data.setLength(0);
			}
		}
		throw invalid();
	}

	/** 保留供应商计量帧，不将推理过程、角色和原生工具输入混入正文。 */
	private void delta(JsonNode frame) throws IOException {
		var choices = frame.path("choices");
		if (frame.has("error") || !choices.isArray())
			throw invalid();
		if (frame.path("usage").isObject())
			this.usage = frame.path("usage");
		if (choices.isEmpty())
			return;
		var choice = choices.path(0);
		if (finish != null || choices.size() != 1 || choice.path("index").asInt(0) != 0)
			throw invalid();
		var value = choice.path("delta");
		if (!value.isObject() || value.hasNonNull("function_call"))
			throw invalid();
		var calls = value.path("tool_calls");
		if (calls.size() > 0) {
			if (!nativeTools || !calls.isArray() || calls.size() != 1 || calls.path(0).path("index").asInt(0) != 0)
				throw invalid();
			tool = true;
			var function = calls.path(0).path("function");
			append(name, function, "name", 64);
			append(arguments, function, "arguments", 8192);
		}
		if (!tool && value.hasNonNull("content")) {
			String part = append(text, value, "content", 8192);
			if (!part.isEmpty())
				onText.accept(part);
		}
		if (choice.hasNonNull("finish_reason")) {
			finish = choice.path("finish_reason").asString("");
			if (!(tool ? "tool_calls" : "stop").equals(finish))
				throw invalid();
		}
	}

	/** 对每段及拼接总长同时检查，避免将异常帧写入客户端。 */
	private String append(StringBuilder target, JsonNode node, String field, int max) throws IOException {
		if (!node.hasNonNull(field))
			return "";
		if (!node.path(field).isString())
			throw invalid();
		String part = node.path(field).asString();
		if (part.indexOf(0) >= 0 || target.length() + part.length() > max)
			throw invalid();
		target.append(part);
		return part;
	}

	/** 结束原因与终止帧必须同时存在，截断输出不能进入后续工具执行。 */
	private JsonNode assembleCompletion() throws IOException {
		if (finish == null)
			throw invalid();
		Object message = tool
				? Map.of("tool_calls",
						List.of(Map.of("function", Map.of("name", name.toString(), "arguments", arguments.toString()))))
				: Map.of("content", text.toString());
		var result = JSON.createObjectNode();
		result.set("choices", JSON.valueToTree(List.of(Map.of("finish_reason", finish, "message", message))));
		if (this.usage != null)
			result.set("usage", this.usage);
		return result;
	}

	/** 异常不附加上游响应片段。 */
	private ProtocolException invalid() {
		return new ProtocolException("助手流式响应格式不完整或超过限制");
	}

}
