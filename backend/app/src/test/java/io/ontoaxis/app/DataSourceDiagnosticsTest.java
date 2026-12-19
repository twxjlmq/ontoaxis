package io.ontoaxis.app;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import com.sun.net.httpserver.HttpServer;
import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.config.TrinoProperties;
import io.ontoaxis.dataconnection.dto.DatabaseConnectionDTO;
import io.ontoaxis.dataconnection.integration.RemoteSourceClient;
import io.ontoaxis.dataconnection.integration.SourceCredentials;
import io.ontoaxis.dataconnection.integration.TrinoMetadataClient;
import io.ontoaxis.dataconnection.service.impl.DataSourceService;
import io.ontoaxis.dataconnection.service.impl.DynamicCatalogService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证试连诊断能定位拒绝原因，且详细日志不暴露连接与授权原文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class DataSourceDiagnosticsTest {

	private static final DataReadProperties READ_LIMITS = new DataReadProperties(125_000, 250, 200_000, 2_000_000, 80,
			90);

	private final Logger logger = (Logger) LoggerFactory.getLogger("io.ontoaxis.dataconnection");

	private final ListAppender<ILoggingEvent> events = new ListAppender<>();

	private final Level previous = logger.getLevel();

	@BeforeEach
	void capture() {
		logger.setLevel(Level.INFO);
		events.start();
		logger.addAppender(events);
	}

	@AfterEach
	void restoreAndCheckSecrets() {
		SafeLogger.configureSensitiveFields(Set.of());
		logger.detachAppender(events);
		logger.setLevel(previous);
		events.stop();
		for (var event : events.list) {
			if (event.getThrowableProxy() != null)
				assertThat(ThrowableProxyUtil.asString(event.getThrowableProxy())).doesNotContain("hidden", "jdbc:",
						"CREATE CATALOG", "SHOW SCHEMAS", "10.0.0.8", "X-Trino");
			assertThat(event.getFormattedMessage()).doesNotContain("hidden", "jdbc:", "CREATE CATALOG", "SHOW SCHEMAS",
					"10.0.0.8", "statement_timeout", "X-Trino", "\r", "\n");
		}
	}

	private DynamicCatalogService service(TrinoProperties properties, TrinoMetadataClient client) {
		var credentials = new SourceCredentials(properties, Base64.getEncoder().encodeToString(new byte[32]));
		return new DynamicCatalogService(properties, credentials, client, new DataSourceService(Optional.empty(),
				properties, Optional.empty(),
				org.mockito.Mockito.mock(io.ontoaxis.dataconnection.service.impl.SourceActivityService.class),
				java.util.Optional.empty(),
				org.mockito.Mockito.mock(io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository.class)));
	}

	private DatabaseConnectionDTO input(String host, int port) {
		return new DatabaseConnectionDTO("postgresql", host, port, "hiddenDb", "hiddenUser", "hiddenPassword",
				Map.of("statement_timeout", "30000"));
	}

	/** 默认级别下拒绝只告警一次，保持原 HTTP 状态和安全提示。 */
	@Test
	void warnsBeforeContactingTrino() {
		var properties = new TrinoProperties(null, Map.of(), Set.of(), true, Set.of());
		try (var client = new TrinoMetadataClient(properties, "", READ_LIMITS)) {
			var service = service(properties, client);
			assertRejected(service, input("127.0.0.1", 5432), "LOOPBACK_ADDRESS");
			assertRejected(service, input("10.0.0.8", 15432), "PORT_NOT_ALLOWED");
			assertRejected(service, input("jdbc:hidden\r\nforged", 5432), "INVALID_HOST_FORMAT");
			assertRejected(service, input("192.0.2.1", 5432), "NON_PRIVATE_IPV4");
			assertRejected(service(new TrinoProperties(null, Map.of(), Set.of(), false, Set.of()), client),
					input("10.0.0.8", 5432), "PRIVATE_IPV4_DISABLED");
		}
	}

	private void assertRejected(DynamicCatalogService service, DatabaseConnectionDTO input, String reason) {
		int before = events.list.size();
		assertThatThrownBy(() -> service.test(input)).isInstanceOfSatisfying(BusinessException.class, ex -> {
			assertThat(ex.status()).isEqualTo(422);
			assertThat(ex.code()).isEqualTo("INVALID_DATABASE_TARGET");
			assertThat(ex.getMessage()).doesNotContain(reason);
		});
		assertThat(events.list).hasSize(before + 1);
		assertThat(events.list.getLast().getLevel()).isEqualTo(Level.WARN);
		assertThat(ThrowableProxyUtil.asString(events.list.getLast().getThrowableProxy()))
			.contains("BusinessException: 数据库地址或端口不在允许范围内", "DatabaseTarget.invalid(", "DatabaseTarget.endpoint(");
		assertThat(events.list.getLast().getFormattedMessage()).contains("reason=" + reason, "connector=postgresql",
				"port=" + input.port(), "defaultPort=5432", "catalog=oa_test_");
	}

	/** 账号或库名缺失时，日志能区分两个校验阶段。 */
	@Test
	void showsTheFailingInputStage() {
		var properties = new TrinoProperties(null, Map.of(), Set.of(), true, Set.of());
		try (var client = new TrinoMetadataClient(properties, "", READ_LIMITS)) {
			var service = service(properties, client);
			for (String user : List.of("", "hiddenUser")) {
				var request = new DatabaseConnectionDTO("postgresql", "10.0.0.8", 5432, "", user, "hiddenPassword",
						Map.of());
				assertThatThrownBy(() -> service.test(request)).isInstanceOf(BusinessException.class);
				var event = events.list.getLast();
				assertThat(event.getFormattedMessage()).contains(user.isEmpty() ? "stage=account" : "stage=jdbc");
				assertThat(ThrowableProxyUtil.asString(event.getThrowableProxy())).contains("BusinessException",
						"DynamicCatalogService.install(");
			}
			assertThat(events.list).hasSize(2);
		}
	}

	/** 重现开发机的 MySQL 回环拒绝，在发往 Trino 之前即可核对输入和策略。 */
	@Test
	void explainsMysqlLoopbackBeforeConnecting() {
		SafeLogger.configureMasking(false, Set.of("host"));
		logger.setLevel(Level.TRACE);
		var properties = new TrinoProperties(null, Map.of(), Set.of(), true, Set.of());
		var input = new DatabaseConnectionDTO("mysql", "127.0.0.1", 3306, "", "local_reader", "hiddenPassword",
				Map.of());
		try (var client = new TrinoMetadataClient(properties, "", READ_LIMITS)) {
			var service = service(properties, client);
			assertThatThrownBy(() -> service.test(input)).isInstanceOfSatisfying(BusinessException.class, failure -> {
				assertThat(failure.status()).isEqualTo(422);
				assertThat(failure.getMessage()).doesNotContain("127.0.0.1", "local_reader");
			});
			assertThat(messages(Level.DEBUG))
				.anySatisfy(line -> assertThat(line).contains("operation=TEST", "connector=mysql", "host=127.0.0.1",
						"port=3306", "database=(实例级连接)", "username=local_reader", "passwordProvided=true"));
			assertThat(messages(Level.TRACE)).singleElement().asString().contains("resolvedIps=127.0.0.1");
			assertThat(messages(Level.WARN)).singleElement()
				.asString()
				.contains("host=127.0.0.1", "rejectedIp=127.0.0.1", "reason=LOOPBACK_ADDRESS", "回环地址", "Trino 可达");
			assertThat(messages(Level.DEBUG)).noneMatch(line -> line.contains("开始执行 Trino 请求"));
		}
	}

	/** 部署环境即使调到 TRACE，输入和地址仍按配置隐藏，原因与建议可见。 */
	@Test
	void keepsRejectionActionableWithMaskingEnabled() {
		logger.setLevel(Level.TRACE);
		var properties = new TrinoProperties(null, Map.of(), Set.of(), true, Set.of());
		try (var client = new TrinoMetadataClient(properties, "", READ_LIMITS)) {
			var service = service(properties, client);
			assertThatThrownBy(() -> service.test(input("127.0.0.1", 5432))).isInstanceOf(BusinessException.class);
			assertThat(messages(Level.DEBUG)).anySatisfy(
					line -> assertThat(line).contains("host=[REDACTED]", "database=[REDACTED]", "username=[REDACTED]"));
			assertThat(messages(Level.TRACE)).singleElement().asString().contains("resolvedIps=[REDACTED]");
			assertThat(messages(Level.WARN)).singleElement()
				.asString()
				.contains("rejectedIp=[REDACTED]", "回环地址")
				.doesNotContain("127.0.0.1");
		}
	}

	/** 使用本机模拟协调器验证成功、拒绝与超出白名单的远端错误。 */
	@Test
	void correlatesStagesWithoutRecordingRemoteErrors() throws Exception {
		logger.setLevel(Level.TRACE);
		var dropStatus = new AtomicInteger(200);
		var reply = new AtomicReference<>("{\"id\":\"hiddenQuery\"}");
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/v1/statement", exchange -> {
			try (exchange) {
				var sql = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
				var bytes = (sql.startsWith("SHOW") ? reply.get() : "{\"id\":\"q\"}").getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(sql.startsWith("DROP") ? dropStatus.get() : 200, bytes.length);
				exchange.getResponseBody().write(bytes);
			}
		});
		server.start();
		var properties = new TrinoProperties(URI.create("http://127.0.0.1:" + server.getAddress().getPort()), Map.of(),
				Set.of(), true, Set.of(15432));
		try (var client = new TrinoMetadataClient(properties, "", READ_LIMITS)) {
			var service = service(properties, client);
			var request = input("10.0.0.8", 15432);
			assertThat(service.test(request)).isZero();
			var success = messages(Level.INFO).getFirst();
			assertThat(success).contains("elapsedMs=", "schemas=0");
			String catalog = success.split("catalog=")[1].split(" ")[0];
			assertThat(messages(Level.DEBUG)).anyMatch(line -> line.contains("policy=PRIVATE_IPV4"));
			for (String stage : Set.of("CREATE", "SCHEMAS", "DROP"))
				assertThat(messages(Level.TRACE))
					.anyMatch(line -> line.contains("catalog=" + catalog + " stage=" + stage));
			reply.set("{\"id\":\"q\",\"error\":{\"errorName\":\"ACCESS_DENIED\",\"message\":\"hiddenDetail\"}}");
			assertThatThrownBy(() -> service.test(request)).hasMessageContaining("拒绝访问");
			assertThat(messages(Level.WARN)).singleElement().asString().contains("reason=ACCESS_DENIED");
			reply.set("{\"id\":\"q\",\"error\":{\"errorName\":\"hiddenCode\",\"message\":\"hiddenDetail\"}}");
			assertThatThrownBy(() -> service.test(request)).hasMessageContaining("连接失败");
			assertThat(messages(Level.ERROR)).singleElement()
				.asString()
				.contains("stage=SCHEMAS", "reason=QUERY_FAILED", "code=TRINO_UNAVAILABLE");
			assertThat(messages(Level.INFO)).hasSize(1);

			reply.set("""
					{"id":"q","error":{"errorName":"JDBC_ERROR","failureInfo":{"type":"hiddenWrapper",
					"cause":{"type":"java.net.ConnectException","message":"hiddenDetail"}}}}
					""");
			assertThatThrownBy(() -> service.test(request)).hasMessageContaining("连接失败");
			assertThat(messages(Level.ERROR).getLast()).contains("reason=JDBC_ERROR", "java.net.ConnectException",
					"Trino 建立连接失败", "目标端口");

			reply.set("{hiddenInvalidBody");
			assertThatThrownBy(() -> service.test(request)).isInstanceOf(BusinessException.class)
				.hasCauseInstanceOf(tools.jackson.core.JacksonException.class);
			var errors = events.list.stream().filter(event -> event.getLevel() == Level.ERROR).toList();
			assertThat(errors).hasSize(3);
			assertThat(ThrowableProxyUtil.asString(errors.getLast().getThrowableProxy())).contains("tools.jackson",
					"TrinoMetadataClient.executeTrinoStatement(");

			// 清理故障需要独立预警，不能将最初的权限拒绝替换成清理异常。
			dropStatus.set(503);
			reply.set("{\"id\":\"q\",\"error\":{\"errorName\":\"PERMISSION_DENIED\"}}");
			assertThatThrownBy(() -> service.test(request)).hasMessageContaining("拒绝访问");
			assertThat(messages(Level.WARN)).hasSize(3)
				.filteredOn(line -> line.contains("stage=DROP"))
				.singleElement()
				.asString()
				.contains("httpStatus=503", "reason=HTTP_STATUS", "catalog=oa_test_");
			assertThat(messages(Level.ERROR)).hasSize(3);
		}
		finally {
			server.stop(0);
		}
	}

	@Test
	void retainsTheParsingCauseForInvalidApiContent() {
		try (var client = new RemoteSourceClient(Set.of())) {
			assertThatThrownBy(
					() -> client.validateContent(true, "application/json", "{hidden".getBytes(StandardCharsets.UTF_8)))
				.isInstanceOf(BusinessException.class)
				.hasCauseInstanceOf(tools.jackson.core.JacksonException.class);
			assertThat(events.list).hasSize(1);
			assertThat(ThrowableProxyUtil.asString(events.list.getFirst().getThrowableProxy()))
				.contains("BusinessException", "RemoteSourceClient.validateContent(", "Caused by:", "tools.jackson");
		}
	}

	@Test
	void diagnosesRemotePolicyAndKeyConfiguration() {
		logger.setLevel(Level.TRACE);
		try (var client = new RemoteSourceClient(Set.of())) {
			assertThatThrownBy(() -> client.verify("https://hidden.invalid/hidden", true, null))
				.hasMessageContaining("HTTPS");
			assertThat(messages(Level.WARN)).singleElement()
				.asString()
				.contains("stage=resource", "reason=HOST_NOT_ALLOWED");
		}
		var properties = new TrinoProperties(URI.create("https://hidden.invalid"), Map.of(), Set.of(), false, Set.of());
		assertThatThrownBy(() -> new SourceCredentials(properties, "").seal("test", "hidden", input("hidden", 5432)))
			.hasMessageContaining("凭据");
		assertThat(messages(Level.ERROR)).singleElement().asString().contains("stage=key", "reason=KEY_NOT_CONFIGURED");
	}

	private List<String> messages(Level level) {
		return events.list.stream()
			.filter(event -> event.getLevel() == level)
			.map(ILoggingEvent::getFormattedMessage)
			.toList();
	}

}
