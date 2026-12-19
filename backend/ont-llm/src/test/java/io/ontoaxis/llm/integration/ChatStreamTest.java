package io.ontoaxis.llm.integration;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.ontoaxis.llm.dto.ChatModelDTO;
import io.ontoaxis.llm.service.impl.ModelRegistry;
import io.ontoaxis.core.exception.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 本地 HTTP 回环验证真实事件流、完整 JSON 兼容、断流及取消。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ChatStreamTest {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String DONE = "data: [DONE]\r\n\r\n";

	private final ChatCompletionsClient client = new ChatCompletionsClient();

	private final AtomicInteger requests = new AtomicInteger();

	private final AtomicReference<String> body = new AtomicReference<>();

	private final CountDownLatch first = new CountDownLatch(1);

	private HttpServer server;

	private ModelConnection connection;

	/** 每个测试使用独立随机端口，无真实模型费用。 */
	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/stream", this::respond);
		server.start();
		connection = new ModelConnection(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/stream"),
				null);
	}

	/** 测试失败时也要解除等待，释放临时服务和请求池。 */
	@AfterEach
	void close() throws IOException {
		first.countDown();
		server.stop(0);
		client.close();
	}

	/** 服务端收到第一段已展示的回执才发送第二段，排除完整接收后再切片。 */
	@Test
	void emitsRealDeltasBeforeEnd() {
		var parts = new ArrayList<String>();
		String result = client.ask(connection, definition(false), "指令", Map.of(), Duration.ofSeconds(5), false,
				part -> {
					parts.add(part);
					first.countDown();
				});
		assertThat(result).isEqualTo("订单已完成");
		assertThat(parts).containsExactly("订单", "已完成");
		assertThat(body.get()).contains("\"stream\":true");
		assertThat(requests.get()).isOne();
	}

	/**
	 * JSON 响应和流式计量尾帧使用相同的计数协议。缺失或异常值不能推算为零。
	 */
	@Test
	void reportsOnlyActualUsage() {
		var counts = new ArrayList<String>();
		for (String mode : List.of("json", "json-invalid", "stream")) {
			client.ask(connection, definition(false), "指令", Map.of("mode", mode), Duration.ofSeconds(5), false,
					text -> this.first.countDown(), (input, output) -> counts.add(input + "/" + output));
		}
		assertThat(counts).containsExactly("27/0", "null/null", "31/4");
	}

	/** 原生工具的名称和字典分片只在内部拼接，不能写入回答流。 */
	@Test
	void nativeToolBytesStayPrivate() {
		var parts = new ArrayList<String>();
		var result = client.ask(connection, definition(true), "指令", Map.of("mode", "tool"), Duration.ofSeconds(5), true,
				parts::add);
		assertThat(JSON.readTree(result).at("/arguments/query").asString()).isEqualTo("私有输入");
		assertThat(parts).isEmpty();
		assertThat(body.get()).contains("\"stream\":true", "\"parallel_tool_calls\":false");
	}

	/** 接口支持 JSON 时沿用完整回答，不重复调用；提示词形式的工具请求不开流。 */
	@Test
	void keepsJsonAndPromptToolsWhole() {
		var parts = new ArrayList<String>();
		for (boolean tools : List.of(false, true)) {
			String result = client.ask(connection, definition(tools), "指令", Map.of("mode", "json"),
					Duration.ofSeconds(3), false, parts::add);
			assertThat(result).isEqualTo("完整答复");
			assertThat(JSON.readTree(body.get()).path("stream").asBoolean()).isEqualTo(!tools);
		}
		assertThat(parts).isEmpty();
		assertThat(requests.get()).isEqualTo(2);
	}

	/** 流式响应必须具有完整终止事实，计量尾帧合法，截断和超长不交付成功。 */
	@Test
	void rejectsTruncationAndOversize() throws IOException {
		String content = frame(Map.of("content", "测试"), "stop");
		for (String raw : List.of(content, DONE, frame(Map.of("content", "截断"), "length") + DONE,
				frame(Map.of("content", "甲".repeat(8193)), "stop") + DONE, ":".repeat(530000))) {
			assertThatThrownBy(() -> read(raw)).isInstanceOf(IOException.class);
		}
		assertThat(read(content + "data: {\"choices\":[]}\n\n" + DONE)).isEqualTo("测试");
	}

	/** 服务端未继续返回片段时，绝对超时仍能取消读取，无重试。 */
	@Test
	void deadlineAbortsStalledResponse() {
		assertTimeoutPreemptively(Duration.ofSeconds(3), () -> {
			assertThatThrownBy(() -> client.ask(connection, definition(false), "指令", Map.of(), Duration.ofMillis(600),
					false, part -> {
					}))
				.isInstanceOf(BusinessException.class);
		});
		assertThat(requests.get()).isOne();
	}

	/** 客户端取消后闭合上游，不等待完整回答，也不吞掉调用方的中断原因。 */
	@Test
	void cancelsWhenConsumerDisconnects() {
		BusinessException stop = new BusinessException(409, "AGENT_CANCELLED", "用户取消");
		assertTimeoutPreemptively(Duration.ofSeconds(3), () -> {
			assertThatThrownBy(() -> client.ask(connection, definition(false), "指令", Map.of(), Duration.ofSeconds(10),
					false, part -> {
						throw stop;
					}))
				.isSameAs(stop);
		});
		assertThat(requests.get()).isOne();
	}

	/** 多步调用的下一轮也需核对模型版本、权限和启用状态。 */
	@Test
	void rechecksProviderBeforeEachRound() {
		var registry = mock(ModelRegistry.class);
		var enabled = new ModelRegistry.Provider(connection, List.of("test"), true);
		var disabled = new ModelRegistry.Provider(connection, List.of("test"), false);
		when(registry.loadProviderVersion("provider", 0)).thenReturn(enabled, enabled, disabled);
		var checks = new AtomicInteger();
		var models = new RegisteredTextModels(code -> checks.incrementAndGet(), registry, client);
		var call = models.open(definition(false), "指令", false, part -> {
		});
		assertThat(call.apply(Map.of("mode", "json"))).isEqualTo("完整答复");
		assertThatThrownBy(() -> call.apply(Map.of("mode", "json"))).isInstanceOf(BusinessException.class);
		assertThat(checks.get()).isEqualTo(3);
		assertThat(requests.get()).isOne();
	}

	/** 仅按合成请求分派固定响应。 */
	private void respond(HttpExchange exchange) throws IOException {
		try (exchange) {
			requests.incrementAndGet();
			String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			body.set(request);
			boolean json = request.contains("json");
			exchange.getResponseHeaders()
				.add("Content-Type", json ? "application/json" : "text/event-stream; charset=utf-8");
			exchange.sendResponseHeaders(200, 0);
			var output = exchange.getResponseBody();
			if (json) {
				String usage = request.contains("json-invalid") ? "{\"prompt_tokens\":-1,\"completion_tokens\":\"7\"}"
						: "{\"prompt_tokens\":27,\"completion_tokens\":0}";
				output.write(("{\"usage\":" + usage + ",\"choices\":[{\"message\":{\"content\":\"完整答复\"}}]}")
					.getBytes(StandardCharsets.UTF_8));
				return;
			}
			if (request.contains("parallel_tool_calls")) {
				String one = tool("inv", "{\"tool\":\"查询\",\"arguments\":{", "");
				String two = tool("oke", "\"query\":\"私有输入\"}}", "tool_calls");
				output.write((one + two + DONE).getBytes(StandardCharsets.UTF_8));
				return;
			}
			output.write((": ping\r\n\r\n" + frame(Map.of("content", "订单"), "")).getBytes(StandardCharsets.UTF_8));
			output.flush();
			try {
				if (first.await(4, TimeUnit.SECONDS))
					output.write((frame(Map.of("content", "已完成"), "stop")
							+ "data: {\"choices\":[],\"usage\":{\"prompt_tokens\":31,\"completion_tokens\":4}}\n\n"
							+ DONE)
						.getBytes(StandardCharsets.UTF_8));
			}
			catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
			}
		}
	}

	/**
	 * @return 仅用于协议测试的小型模型帧
	 */
	private String frame(Map<String, Object> delta, String finish) {
		var choice = finish.isEmpty() ? Map.of("delta", delta) : Map.of("delta", delta, "finish_reason", finish);
		return "data: " + JSON.writeValueAsString(Map.of("choices", List.of(choice))) + "\r\n\r\n";
	}

	/**
	 * @return 原生工具调用的其中一段
	 */
	private String tool(String name, String args, String finish) {
		var function = Map.of("name", name, "arguments", args);
		return frame(Map.of("tool_calls", List.of(Map.of("index", 0, "function", function))), finish);
	}

	/**
	 * @return 流式协议聚合得到的文字
	 */
	private String read(String sse) throws IOException {
		var result = new ChatDeltaReader(part -> {
		}, false).read(new ByteArrayInputStream(sse.getBytes(StandardCharsets.UTF_8)));
		return result.at("/choices/0/message/content").asString();
	}

	/**
	 * @return 固定模型和可选工具声明
	 */
	private ChatModelDTO definition(boolean tools) {
		return new ChatModelDTO("provider", 0L, "test", 0.1, tools ? List.of("查询") : List.of());
	}

}
