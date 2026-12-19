package io.ontoaxis.app;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;
import io.ontoaxis.llm.integration.ModelConnection;
import io.ontoaxis.llm.integration.ModelEndpoint;
import io.ontoaxis.llm.integration.ChatCompletionsClient;
import io.ontoaxis.llm.integration.RegisteredTextModels;
import io.ontoaxis.llm.service.impl.ModelRegistry;
import io.ontoaxis.core.exception.BusinessException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 通过回环接口检查出站请求、失败边界和授权，测试不访问外部模型。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ModelGatewayTest {

	@Test
	void restrictsCustomAddressesAndNormalizesOllama() {
		assertThat(ModelEndpoint.parse("http://localhost:11434").toString())
			.isEqualTo("http://127.0.0.1:11434/v1/chat/completions");
		assertThat(ModelEndpoint.parse("https://api.example.com/v1/").getPath()).isEqualTo("/v1/chat/completions");
		for (var bad : List.of("http://example.com", "http://127.0.0.1:8080", "https://user:pwd@api.example.com",
				"https://api.example.com/v1?token=x", "https://169.254.169.254", "https://api.example.com:8443",
				"https://[::1]", "http://127.0.0.1:11434/internal"))
			assertThatThrownBy(() -> ModelEndpoint.parse(bad)).isInstanceOf(BusinessException.class);
		for (var host : List.of("localhost", "10.0.0.1", "169.254.169.254", "::1", "100.100.100.200"))
			assertThatThrownBy(() -> new ModelEndpoint().resolve(host))
				.isInstanceOf(java.net.UnknownHostException.class);
	}

	@Test
	void sendsOnlyApprovedDataAndDoesNotFollowRedirectsOrRetry() throws Exception {
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var requests = new AtomicInteger();
		var auth = new AtomicReference<String>();
		var body = new AtomicReference<String>();
		server.createContext("/v1/chat/completions", exchange -> {
			try (exchange) {
				auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
				body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
				if (requests.incrementAndGet() == 1) {
					byte[] reply = """
							{"choices":[{"message":{"content":"分类结果"}}]}
							""".getBytes(StandardCharsets.UTF_8);
					exchange.sendResponseHeaders(200, reply.length);
					exchange.getResponseBody().write(reply);
				}
				else {
					exchange.getResponseHeaders().add("Location", "/v1/chat/completions");
					exchange.sendResponseHeaders(307, -1);
				}
			}
		});
		server.createContext("/v1/embeddings", exchange -> {
			try (exchange) {
				var input = new JsonMapper().readTree(exchange.getRequestBody().readAllBytes());
				String vector = switch (input.path("input").asString()) {
					case "空向量" -> "[0,0]";
					case "无效值" -> "[1,false]";
					default -> "[1,0.5,-1]";
				};
				byte[] data = ("{\"data\":[{\"embedding\":" + vector + "}]}").getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, data.length);
				exchange.getResponseBody().write(data);
			}
		});
		server.createContext("/v1/models", exchange -> {
			try (exchange) {
				byte[] data = """
						{"data":[{"id":"llama:3"},{"id":"other"},{"id":"llama:3"},{"id":"<script>"}]}
						""".getBytes(StandardCharsets.UTF_8);
				auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
				exchange.sendResponseHeaders(200, data.length);
				exchange.getResponseBody().write(data);
			}
		});
		server.start();
		try {
			var connection = new ModelConnection(
					URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/chat/completions"),
					"fixture-key");
			assertThat(connection.toString()).doesNotContain("fixture-key");
			var registry = mock(ModelRegistry.class);
			when(registry.loadProviderVersion("p", 2))
				.thenReturn(new ModelRegistry.Provider(connection, List.of("demo"), true));
			var client = new ChatCompletionsClient();
			assertThat(client.discover(connection)).containsExactly("llama:3", "other");
			assertThat(auth.get()).isEqualTo("Bearer fixture-key");
			var models = new RegisteredTextModels(code -> assertThat(code).isEqualTo("system:llm-provider:execute"),
					registry, client);
			var denied = new RegisteredTextModels(code -> {
				throw new BusinessException(403, "DENIED", "无权限");
			}, registry, client);
			assertThatThrownBy(() -> denied.open("p", 2, "demo", "分类")).isInstanceOf(BusinessException.class)
				.hasMessage("无权限");
			assertThatThrownBy(() -> models.open("p", 2, "other", "分类")).isInstanceOf(BusinessException.class)
				.hasMessageContaining("不可用");
			assertThat(models.embed("p", 2, "demo", "订单")).containsExactly(1f, 0.5f, -1f);
			for (String invalid : List.of("空向量", "无效值", "x".repeat(2201)))
				assertThatThrownBy(() -> models.embed("p", 2, "demo", invalid)).isInstanceOf(BusinessException.class);
			assertThatThrownBy(() -> denied.embed("p", 2, "demo", "订单")).isInstanceOf(BusinessException.class);
			var call = models.open("p", 2, "demo", "分类");
			assertThatThrownBy(() -> call.apply(Map.of("value", "a".repeat(8192))))
				.isInstanceOf(BusinessException.class)
				.hasMessageContaining("过长");
			assertThat(requests.get()).isZero();
			assertThat(call.apply(Map.of("value", "商品"))).isEqualTo("分类结果");
			assertThat(auth.get()).isEqualTo("Bearer fixture-key");
			var payload = new JsonMapper().readTree(body.get());
			assertThat(payload.path("model").asString()).isEqualTo("demo");
			var messages = payload.path("messages");
			assertThat(messages.path(0).path("content").asString()).startsWith("分类");
			assertThat(messages.path(1).path("content").asString()).isEqualTo("{\"value\":\"商品\"}");
			assertThatThrownBy(() -> call.apply(Map.of("value", "第二行"))).isInstanceOf(BusinessException.class)
				.hasMessageContaining("模型调用失败");
			assertThat(requests.get()).isEqualTo(2);
			client.close();
		}
		finally {
			server.stop(0);
		}
	}

}
