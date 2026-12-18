package io.ontoaxis.app;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.sun.net.httpserver.HttpServer;
import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.config.TrinoProperties;
import io.ontoaxis.dataconnection.dto.CatalogDTO;
import io.ontoaxis.dataconnection.dto.DataSourceDTO;
import io.ontoaxis.dataconnection.dto.DatabaseConnectionDTO;
import io.ontoaxis.dataconnection.entity.OntDataSource;
import io.ontoaxis.dataconnection.integration.DatabaseConnector;
import io.ontoaxis.dataconnection.integration.SourceCredentials;
import io.ontoaxis.dataconnection.integration.TrinoMetadataClient;
import io.ontoaxis.dataconnection.service.impl.DataSourceService;
import io.ontoaxis.dataconnection.service.impl.DynamicCatalogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 元数据直接协议和真实目录的只读验证。 */
class TrinoMetadataTest {

	private static final DataReadProperties READ_LIMITS = new DataReadProperties(125_000, 250, 200_000, 2_000_000, 80,
			90);

	/** MySQL 按实例接入，其他连接器需要数据库或服务名称。 */
	@Test
	void databaseNameFollowsConnectorScope() {
		for (var type : DatabaseConnector.values()) {
			assertThat(type.databaseLabel).isNotBlank();
			if (type == DatabaseConnector.MYSQL) {
				assertThat(type.url("db:3306", "erp")).isEqualTo(type.url("db:3306", ""));
				assertThat(type.url("db:3306", "erp", Map.of("characterEncoding", "UTF-8")))
					.isEqualTo(type.url("db:3306", "", Map.of("characterEncoding", "UTF-8")));
				assertThatThrownBy(() -> type.url("db:3306", "erp/other")).hasMessageContaining("数据库或服务名");
			}
			else
				assertThatThrownBy(() -> type.url("db:" + type.port, "")).hasMessageContaining("数据库或服务名");
		}
	}

	@Test
	void jdbcParametersFollowDriverSyntax() {
		for (var type : DatabaseConnector.values()) {
			String db = type == DatabaseConnector.MYSQL ? "" : "erp";
			for (var option : type.parameters) {
				assertThat(type.url("db:3306", db, Map.of(option.key, option.example)))
					.isNotEqualTo(type.url("db:3306", db));
			}
			for (String key : List.of("user", "password", "host", "options", "socketFactory", "databaseName", "PGHOST",
					"access_token", "Proxy-Host", "pwd", "loggerFile", "PGDBNAME", "userName", "useConfigs",
					"allowLoadLocalInfile", "AUTHENTICATION", "ssl_Key", "sessionVariables", "socketFactoryArg",
					"transform", "custom_http_headers")) {
				assertThatThrownBy(() -> type.url("db:3306", db, Map.of(key, "value"))).hasMessageContaining("不支持");
			}
		}
		assertThat(DatabaseConnector.MYSQL
			.url("db:3306", "", Map.of("characterEncoding", "UTF-8", "connectionTimeZone", "Asia/Shanghai"))).isEqualTo(
					"jdbc:mysql://address=(host=db)(port=3306)(connectionTimeZone=Asia%2FShanghai)(characterEncoding=UTF-8)");
		assertThat(DatabaseConnector.POSTGRESQL
			.url("db:5432", "erp", Map.of("statement_timeout", "30000", "ApplicationName", "QA Test"))).isEqualTo(
					"jdbc:postgresql://db:5432/erp?options=-c%20statement_timeout%3D30000&ApplicationName=QA%20Test");
		assertThat(DatabaseConnector.SQLSERVER.url("db:1433", "erp",
				Map.of("loginTimeout", "10", "responseBuffering", "full")))
			.isEqualTo("jdbc:sqlserver://db:1433;databaseName=erp;loginTimeout=10;responseBuffering=full");
		assertThatThrownBy(
				() -> DatabaseConnector.SQLSERVER.url("db:1433", "erp", Map.of("applicationName", "app;user=other")))
			.hasMessageContaining("applicationName");
		assertThatThrownBy(
				() -> DatabaseConnector.MYSQL.url("db:3306", "", Map.of("characterEncoding", "Unknown-Charset")))
			.hasMessageContaining("characterEncoding");
		assertThatThrownBy(() -> DatabaseConnector.POSTGRESQL.url("db:5432", "erp", Map.of("connectTimeout", "301")))
			.hasMessageContaining("connectTimeout");
	}

	@Test
	void acceptsCustomParametersWithoutReplacingProtectedSettings() {
		assertThat(DatabaseConnector.POSTGRESQL.url("db:5432", "erp",
				Map.of("ApplicationName", "ERP", "preferQueryMode", "simple", "currentSchema", "public,orders")))
			.isEqualTo(
					"jdbc:postgresql://db:5432/erp?ApplicationName=ERP&currentSchema=public%2Corders&preferQueryMode=simple");
		assertThat(DatabaseConnector.MYSQL.url("db:3306", "",
				Map.of("useUnicode", "true", "serverTimezone", "Asia/Shanghai")))
			.isEqualTo("jdbc:mysql://address=(host=db)(port=3306)(serverTimezone=Asia%2FShanghai)(useUnicode=true)");
		assertThat(DatabaseConnector.SQLSERVER.url("db:1433", "erp", Map.of("packetSize", "4096")))
			.endsWith(";packetSize=4096");
		assertThat(DatabaseConnector.ORACLE.url("db:1521", "erp", Map.of("oracle.jdbc.defaultRowPrefetch", "20")))
			.endsWith("?oracle.jdbc.defaultRowPrefetch=20");
		assertThat(DatabaseConnector.CLICKHOUSE.url("db:8123", "erp", Map.of("max_threads", "4")))
			.endsWith("?max_threads=4");
		for (String value : List.of("", " ", "x;user=abc", "x)(port=1", "x&host=other", "%26password", "abc\nxyz")) {
			assertThatThrownBy(() -> DatabaseConnector.SQLSERVER.url("db:1433", "erp", Map.of("custom", value)))
				.hasMessageContaining("参数");
		}
		for (String key : List.of("a=b", "bad name", "X&y", "__proto__", "CONNECTTIMEOUT")) {
			assertThatThrownBy(() -> DatabaseConnector.POSTGRESQL.url("db:5432", "erp", Map.of(key, "1")))
				.hasMessageContaining("参数");
		}
	}

	@Test
	void checksRemoteContentAndRejectsUnsafeTargets() {
		try (var client = new io.ontoaxis.dataconnection.integration.RemoteSourceClient(Set.of("docs.example"))) {
			for (var value : List.of("http://docs.example/data", "https://other.example/",
					"https://docs.example@other.example/", "https://docs.example:8080/",
					"https://docs.example/data?key=secret", "https://docs.example/#fragment", "https://localhost/")) {
				assertThatThrownBy(() -> client.verify(value, true, null)).hasMessageContaining("HTTPS");
			}
			var json = "[{\"id\":1}]".getBytes(StandardCharsets.UTF_8);
			client.validateContent(true, "application/json", json);
			client.validateContent(false, "text/markdown", json);
			assertThatThrownBy(
					() -> client.validateContent(true, "application/json", "not json".getBytes(StandardCharsets.UTF_8)))
				.hasMessageContaining("格式");
			assertThatThrownBy(() -> client.validateContent(false, "text/html", json)).hasMessageContaining("格式");
			assertThatThrownBy(() -> client.validateContent(false, "application/pdf", json)).hasMessageContaining("格式");
		}
	}

	@Test
	void refusesUnsafeAuthorizationBeforeNetwork() {
		try (var client = new io.ontoaxis.dataconnection.integration.RemoteSourceClient(Set.of("trusted.invalid"))) {
			for (var headers : List.of(Map.of("Host", "elsewhere"), Map.of("Cookie", "session"),
					Map.of("X-Key", "a\r\nX-Test: b"), Map.of("X-Auth", "one", "x-auth", "two"),
					Map.of("X-Forwarded-Host", "foo"), Map.of("Content-Length", "9"))) {
				var auth = new io.ontoaxis.dataconnection.dto.RemoteAuthDTO(
						io.ontoaxis.dataconnection.entity.RemoteAuthType.CUSTOM, null, null, null, null, headers);
				assertThatThrownBy(() -> client.verify("https://trusted.invalid/data", true, auth))
					.hasMessageContaining("授权字段");
			}
			var oauth = new io.ontoaxis.dataconnection.dto.RemoteAuthDTO(
					io.ontoaxis.dataconnection.entity.RemoteAuthType.OAUTH2, "id", "test-secret",
					"https://other.invalid/token", null, null);
			assertThatThrownBy(() -> client.verify("https://trusted.invalid/data", false, oauth))
				.hasMessageContaining("HTTPS");
			assertThat(oauth.toString()).doesNotContain("test-secret");
		}
	}

	private TrinoMetadataClient connect(String address) {
		var definition = new TrinoProperties.Catalog("postgresql", "postgresql:5432/ontoaxis", "catalog:ontoaxis");
		return new TrinoMetadataClient(new TrinoProperties(URI.create(address), Map.of("ontoaxis", definition),
				java.util.Set.of(), false, java.util.Set.of()), "", READ_LIMITS);
	}

	@Test
	void followsOnlyCoordinatorPages() throws Exception {
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		String origin = "http://127.0.0.1:" + server.getAddress().getPort();
		var next = new java.util.concurrent.atomic.AtomicReference<>(origin + "/v1/statement/queued/query/key/1");
		server.createContext("/v1/statement", exchange -> {
			try (exchange) {
				String sql = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
				String response = switch (sql) {
					case "SHOW SCHEMAS FROM \"ontoaxis\"" -> "{\"id\":\"q\",\"nextUri\":\"" + next.get() + "\"}";
					case "" -> "{\"id\":\"q\",\"data\":[[\"public\"],[\"information_schema\"]]}";
					case "SHOW TABLES FROM \"ontoaxis\".\"public\"" -> "{\"id\":\"q\",\"data\":[[\"orders\"]]}";
					case "SHOW COLUMNS FROM \"ontoaxis\".\"public\".\"orders\"" ->
						"{\"id\":\"q\",\"data\":[[\"id\",\"bigint\",\"\",\"\"]]}";
					default -> "{}";
				};
				var bytes = response.getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, bytes.length);
				exchange.getResponseBody().write(bytes);
			}
		});
		server.start();
		try (var client = connect(origin)) {
			assertThat(client.browse("ontoaxis", "", "")).hasSize(1);
			assertThat(client.browse("ontoaxis", "public", "orders").getFirst().type()).isEqualTo("bigint");
			assertThatThrownBy(() -> client.browse("ontoaxis", "unknown", "")).hasMessageContaining("不存在");
			next.set("http://127.0.0.1:1/v1/statement/queued/query/key/1");
			assertThatThrownBy(() -> client.browse("ontoaxis", "", "")).hasMessageContaining("连接失败");
		}
		finally {
			server.stop(0);
		}
	}

	/**
	 * 候选键和空值按预览的真实单元格跨页计算，不能从截断后的展示文本反推。
	 */
	@Test
	void sampleHintsUseOnlyTheBoundedPreview() throws Exception {
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		String origin = "http://127.0.0.1:" + server.getAddress().getPort();
		var queries = new java.util.concurrent.atomic.AtomicInteger();
		String first = """
				[[1,"NULL",null,7,"%s",true," ","{}"]]
				""".formatted("x".repeat(255) + "😀");
		server.createContext("/v1/statement", exchange -> {
			try (exchange) {
				String sql = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
				String response = switch (sql) {
					case String s when s.startsWith("SHOW SCHEMAS") -> """
							{"id":"q","data":[["public"]]}
							""";
					case String s when s.startsWith("SHOW TABLES") -> """
							{"id":"q","data":[["orders"]]}
							""";
					case String s when s.startsWith("SHOW COLUMNS") -> """
							{"id":"q","data":[["id","bigint"],["code","varchar(80)"],["note","varchar"],
							 ["duplicate","integer"],["long_text","varchar"],["valid","boolean"],
							 ["blank","char(3)"],["object","json"]]}
							""";
					case "" -> """
							{"id":"q","data":[[2,"next","NULL",7,"short",false,"x","[]"]]}
							""";
					default -> switch (queries.incrementAndGet()) {
						case 1 -> """
								{"id":"q","data":%s,"nextUri":"%s/v1/statement/executing/q/key/1"}
								""".formatted(first, origin);
						case 2 -> "{\"id\":\"q\",\"data\":" + first + "}";
						default -> "{\"id\":\"q\",\"data\":[]}";
					};
				};
				var bytes = response.getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, bytes.length);
				exchange.getResponseBody().write(bytes);
			}
		});
		server.start();
		try (var client = connect(origin)) {
			var binding = new CatalogDTO("ontoaxis", null, null, null, Map.of());
			var preview = client.sample(binding, "public", "orders", "");
			assertThat(preview.rows()).hasSize(2);
			assertThat(preview.rows().getFirst()).containsSequence("NULL", "NULL").contains("x".repeat(255) + "…");
			assertThat(preview.nullCounts()).containsExactly(0, 0, 1, 0, 0, 0, 0, 0);
			assertThat(preview.keyCandidates()).containsExactly("id", "code");
			var single = client.sample(binding, "public", "orders", "");
			assertThat(single.rows()).hasSize(1);
			assertThat(single.keyCandidates()).isEmpty();
			var empty = client.sample(binding, "public", "orders", "");
			assertThat(empty.nullCounts()).containsExactly(0, 0, 0, 0, 0, 0, 0, 0);
			assertThat(empty.keyCandidates()).isEmpty();
			assertThat(queries).hasValue(3);
		}
		finally {
			server.stop(0);
		}
	}

	/** 模拟 MySQL 返回多个库，验证试连、保存后的浏览及同实例换库的实际请求。 */
	@Test
	void mysqlFiltersVisibleSchemasAndValidatesEveryPath() throws Exception {
		var session = new java.util.concurrent.atomic.AtomicReference<String>();
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var statements = new java.util.concurrent.CopyOnWriteArrayList<String>();
		server.createContext("/v1/statement", exchange -> {
			try (exchange) {
				String sql = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
				session.set(exchange.getRequestHeaders().getFirst("X-Trino-Session"));
				statements.add(sql);
				String data = switch (sql) {
					case String s when s.startsWith("SHOW SCHEMAS") ->
						"[[\"sales_db\"],[\"salesXdb\"],[\"erp\"],[\"information_schema\"]]";
					case String s when s.toUpperCase(java.util.Locale.ROOT).startsWith("SELECT") -> "[[42],[null]]";
					case String s when s.startsWith("SHOW TABLES") -> "[[\"orders\"]]";
					case String s when s.startsWith("SHOW COLUMNS") -> "[[\"id\",\"bigint\"]]";
					default -> "[]";
				};
				var bytes = ("{\"id\":\"q\",\"data\":" + data + "}").getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, bytes.length);
				exchange.getResponseBody().write(bytes);
			}
		});
		server.start();
		var properties = new TrinoProperties(URI.create("http://127.0.0.1:" + server.getAddress().getPort()), Map.of(),
				Set.of(), true, Set.of());
		var secrets = new SourceCredentials(properties, Base64.getEncoder().encodeToString(new byte[32]));
		var actor = new AuthenticatedIdentity("issuer", "sub", "name");
		var request = new DatabaseConnectionDTO("mysql", "10.1.1.9", 3306, "sales_db", "reader", "sample", Map.of());
		var source = new OntDataSource(actor, "订单",
				secrets.seal("oa_src_" + "0".repeat(32), "10.1.1.9:3306/sales_db", request), "测试");
		var store = new DataSourceService(java.util.Optional.empty(), properties, java.util.Optional.empty(),
				org.mockito.Mockito.mock(io.ontoaxis.dataconnection.service.impl.SourceActivityService.class),
				java.util.Optional.empty(),
				org.mockito.Mockito.mock(io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository.class)) {
			@Override
			public CatalogDTO activeCatalog(AuthenticatedIdentity current, String id) {
				return source.connection();
			}

			@Override
			public CatalogDTO editableCatalog(AuthenticatedIdentity current, String id, long version,
					String connector) {
				return source.connection();
			}

			@Override
			public DataSourceDTO update(AuthenticatedIdentity current, String id, String name, String purpose,
					long version, CatalogDTO replacement) {
				source.bind(replacement);
				return source.view(replacement.connector(), replacement.address());
			}
		};
		try (var client = new TrinoMetadataClient(properties, "", READ_LIMITS)) {
			var service = new DynamicCatalogService(properties, secrets, client, store);
			assertThat(service.test(request)).isOne();
			assertThat(session.get()).isEqualTo("query_max_run_time=25s");
			assertThat(statements.getFirst()).contains("jdbc:mysql://10.1.1.9:3306").doesNotContain("sales_db");
			assertThat(service.metadata(actor, "id", "", "")).extracting(row -> row.name()).containsExactly("sales_db");
			assertThat(service.metadata(actor, "id", "sales_db", "orders").getFirst().name()).isEqualTo("id");
			var preview = service.sample(actor, "id", "sales_db", "orders");
			assertThat(preview.columns()).containsExactly("id");
			assertThat(preview.rows()).containsExactly(List.of("42"), List.of("NULL"));
			assertThat(preview.nullCounts()).containsExactly(1);
			assertThat(preview.keyCandidates()).isEmpty();
			assertThat(statements.getLast()).contains("\"orders\"", "\"id\"", "LIMIT 20").doesNotContain("*");
			client.query("SELECT 1", List.of(), 1, "", false, 1, rows -> {
			});
			assertThat(session.get()).isEqualTo(
					"query_max_run_time=" + READ_LIMITS.timeoutSeconds() + "s,query_max_scan_physical_bytes=1GB");
			assertThatThrownBy(() -> service.sample(actor, "id", "erp", "orders")).hasMessageContaining("不可访问");
			assertThat(statements.getLast()).startsWith("SHOW SCHEMAS");
			assertThatThrownBy(() -> service.sample(actor, "id", "sales_db", "orders; select 1"))
				.hasMessageContaining("不可访问");
			assertThat(statements.getLast()).startsWith("SHOW TABLES");
			for (String table : List.of("", "orders")) {
				assertThatThrownBy(() -> service.metadata(actor, "id", "erp", table)).hasMessageContaining("不可访问");
				assertThat(statements.getLast()).startsWith("SHOW SCHEMAS");
			}
			assertThat(service.testUpdate(actor, "id", 0,
					new DatabaseConnectionDTO("mysql", "10.1.1.9", 3306, "missing", "", "", null)))
				.isZero();
			assertThatThrownBy(() -> service.testUpdate(actor, "id", 0,
					new DatabaseConnectionDTO("mysql", "10.1.1.8", 3306, "erp", "", "", null)))
				.hasMessageContaining("重新输入");
			for (String database : List.of("erp", "", "sales_db")) {
				var change = new DatabaseConnectionDTO("mysql", "10.1.1.9", 3306, database, "", "", null);
				var saved = service.update(actor, "id", "订单", "测试", 0, change);
				assertThat(saved.address()).isEqualTo("10.1.1.9:3306" + (database.isEmpty() ? "" : "/" + database));
				assertThat(secrets.open(source.connection())).contains("_user=reader", "_password=sample");
				var names = service.metadata(actor, "id", "", "").stream().map(row -> row.name()).toList();
				assertThat(names)
					.isEqualTo(database.isEmpty() ? List.of("sales_db", "salesXdb", "erp") : List.of(database));
			}
		}
		finally {
			server.stop(0);
		}
	}

	/** 无预配目录时也能部署。试连失败及事务失败都要删除本次创建的目录。 */
	@Test
	void cleansUpFailedConnections() throws Exception {
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		var statements = new ArrayList<String>();
		var credentials = new ArrayList<String>();
		server.createContext("/v1/statement", exchange -> {
			try (exchange) {
				String sql = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
				statements.add(sql);
				credentials.add(exchange.getRequestHeaders().getFirst("X-Trino-Extra-Credential"));
				var response = statements.size() == 2 ? "{\"id\":\"q\",\"error\":{\"errorName\":\"CONNECTION_ERROR\"}}"
						: "{\"id\":\"q\"}";
				var bytes = response.getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, bytes.length);
				exchange.getResponseBody().write(bytes);
			}
		});
		server.start();
		var properties = new TrinoProperties(URI.create("http://127.0.0.1:" + server.getAddress().getPort()), Map.of(),
				Set.of(), true, Set.of());
		var secrets = new SourceCredentials(properties, Base64.getEncoder().encodeToString(new byte[32]));
		var request = new DatabaseConnectionDTO("postgresql", "10.1.1.9", 5432, "erp", "demo_user", "a+b& ,",
				Map.of("statement_timeout", "30000"));
		try (var client = new TrinoMetadataClient(properties, "", READ_LIMITS)) {
			var service = new DynamicCatalogService(properties, secrets, client,
					new DataSourceService(java.util.Optional.empty(), properties, java.util.Optional.empty(),
							org.mockito.Mockito
								.mock(io.ontoaxis.dataconnection.service.impl.SourceActivityService.class),
							java.util.Optional.empty(), org.mockito.Mockito
								.mock(io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository.class)));
			assertThatThrownBy(() -> service.test(request)).hasMessageContaining("连接失败");
			assertThatThrownBy(
					() -> service.create(new AuthenticatedIdentity("issuer", "sub", "name"), "名称", "用途", request))
				.hasMessageContaining("存储不可用");
			// 模拟试连成功后其他操作已提交，使替换在最终写入时冲突。
			var actor = new AuthenticatedIdentity("issuer", "sub", "name");
			var previous = secrets.seal("oa_src_" + "0".repeat(32), "10.1.1.9:5432/erp", request);
			var store = new DataSourceService(java.util.Optional.empty(), properties, java.util.Optional.empty(),
					org.mockito.Mockito.mock(io.ontoaxis.dataconnection.service.impl.SourceActivityService.class),
					java.util.Optional.empty(), org.mockito.Mockito
						.mock(io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository.class)) {
				@Override
				public CatalogDTO editableCatalog(AuthenticatedIdentity current, String id, long version,
						String connector) {
					return previous;
				}

				@Override
				public io.ontoaxis.dataconnection.dto.DataSourceDTO update(AuthenticatedIdentity current, String id,
						String name, String purpose, long version, CatalogDTO replacement) {
					throw new io.ontoaxis.core.exception.BusinessException(409, "SOURCE_CHANGED", "版本冲突");
				}
			};
			var catalogService = new DynamicCatalogService(properties, secrets, client, store);
			assertThatThrownBy(() -> catalogService.update(actor, "source", "名称", "用途", 0, request))
				.hasMessageContaining("版本冲突");
			assertThat(statements).hasSize(9).noneMatch(sql -> sql.contains(previous.catalog()));
			for (int index : new int[] { 0, 3, 6 }) {
				var catalog = statements.get(index + 1).substring("SHOW SCHEMAS FROM ".length());
				assertThat(statements.get(index)).startsWith("CREATE CATALOG " + catalog + " USING postgresql")
					.contains("jdbc:postgresql://10.1.1.9:5432/erp?options=-c%20statement_timeout%3D30000")
					.doesNotContain("demo_user", "a+b", "connection-password");
				assertThat(statements.get(index + 2)).isEqualTo("DROP CATALOG " + catalog);
				assertThat(credentials.get(index)).isNull();
				assertThat(credentials.get(index + 1)).contains("_user=demo_user", "_password=a%2Bb%26+%2C");
				assertThat(credentials.get(index + 2)).isNull();
			}
			assertThatThrownBy(() -> client.drop("ontoaxis")).hasMessageContaining("无效");
		}
		finally {
			server.stop(0);
		}
	}

	/** 校验认证信息无法跨目录移用，已知数据库按连接器生成固定格式地址。 */
	@Test
	void bindsSecretsAndBuildsConnectorUrls() {
		var properties = new TrinoProperties(null, Map.of(), Set.of(), true, Set.of());
		var secrets = new SourceCredentials(properties, Base64.getEncoder().encodeToString(new byte[32]));
		var input = new DatabaseConnectionDTO("mysql", "db", 3306, "", "读者 +a,b%=", "abc+123", Map.of());
		var binding = secrets.seal("source", "db:3306", input);
		assertThat(secrets.open(binding)).contains("abc%2B123");
		assertThat(secrets.username(binding)).isEqualTo(input.username());
		var reused = secrets.reuse(binding, new DatabaseConnectionDTO("mysql", "db", 3306, "", "", "", Map.of()));
		assertThat(reused.username()).isEqualTo(input.username());
		assertThat(reused.password()).isEqualTo(input.password());
		assertThatThrownBy(() -> secrets
			.open(new CatalogDTO("other", "mysql", "db:3306", binding.encryptedCredentials(), Map.of())))
			.hasMessageContaining("凭据");
		assertThat(DatabaseConnector.MYSQL.url("db:3306", "")).isEqualTo("jdbc:mysql://db:3306");
		assertThat(DatabaseConnector.ORACLE.url("db:1521", "test")).isEqualTo("jdbc:oracle:thin:@//db:1521/test");
		assertThat(DatabaseConnector.SQLSERVER.url("db:1433", "erp"))
			.isEqualTo("jdbc:sqlserver://db:1433;databaseName=erp");
		assertThat(DatabaseConnector.CLICKHOUSE.url("db:8123", "test")).isEqualTo("jdbc:clickhouse://db:8123/test");
	}

	/** 以合成行验证调大预算后可越过旧上限，超出本次范围仍会标记截断。 */
	@Test
	@EnabledIfEnvironmentVariable(named = "ONTOAXIS_TEST_TRINO", matches = "true")
	void configurableBatchLimits() {
		try (var client = connect("http://127.0.0.1:18081")) {
			String sql = "SELECT a, b FROM UNNEST(sequence(1, 401)) t(a) CROSS JOIN UNNEST(sequence(1, 251)) s(b)";
			var count = new java.util.concurrent.atomic.AtomicInteger();
			var report = client.query(sql, List.of(), READ_LIMITS.maxRows(), "", false, READ_LIMITS.batchSize(),
					rows -> count.addAndGet(rows.size()));
			assertThat(report.truncated()).isFalse();
			assertThat(count.get()).isEqualTo(100651);
			assertThat(client.query(sql, List.of(), 10, "", false, 3, rows -> {
			}).truncated()).isTrue();
			assertThatThrownBy(() -> client.query(sql, List.of(), READ_LIMITS.maxRows() + 1, "", false, 3, rows -> {
			})).isInstanceOf(BusinessException.class).hasMessageContaining("执行限制");
		}
	}

	/** 在真实协调器运行合成输入，验证绑定值、空值、截断和仅验证模式。 */
	@Test
	@EnabledIfEnvironmentVariable(named = "ONTOAXIS_TEST_TRINO", matches = "true")
	void boundQueries() {
		try (var client = connect("http://127.0.0.1:18081")) {
			String sql = "WITH sample(x) AS (VALUES 1,2,3) SELECT CAST(? AS varchar) AS txt, CAST(NULL AS varchar) AS optional, DECIMAL '123456789012345678901.12345678912345', x FROM sample";
			var parameters = List.of("小明's ? ; --");
			assertThat(client.query(sql, parameters, 1, "", true, 1, null).rows()).hasSize(1);
			var result = client.query(sql, parameters, 2, "", false, 2, null);
			var batches = new java.util.ArrayList<Integer>();
			var report = client.query(sql, parameters, 3, "", false, 2, rows -> batches.add(rows.size()));
			assertThat(batches).containsExactly(2, 1);
			assertThat(report.rows()).isEmpty();
			assertThat(report.truncated()).isFalse();
			assertThat(result.rows()).hasSize(2);
			assertThat(result.truncated()).isTrue();
			assertThat(result.rows().getFirst().getFirst()).isEqualTo(parameters.getFirst());
			assertThat(result.rows().getFirst().get(1)).isNull();
			assertThat(result.rows().getFirst().get(2)).isEqualTo("123456789012345678901.12345678912345");
			for (int size : List.of(1, 4)) {
				assertThatThrownBy(() -> client.query(sql, parameters, 3, "", false, size, rows -> {
					throw new IllegalStateException("消费方失败");
				})).hasMessageContaining("处理查询结果批次失败").hasRootCauseMessage("消费方失败");
			}
		}
	}

	/** 使用本地部署的 Trino 读取元数据，不查询表内数据。 */
	@Test
	@EnabledIfEnvironmentVariable(named = "ONTOAXIS_TEST_TRINO", matches = "true")
	void localMetadata() {
		try (var client = connect("http://127.0.0.1:18081")) {
			var schemas = client.browse("ontoaxis", "", "");
			assertThat(schemas).anyMatch(s -> s.name().equals("public"));
			var tables = client.browse("ontoaxis", "public", "");
			assertThat(tables).isNotEmpty();
			var fields = client.browse("ontoaxis", "public", tables.getFirst().name());
			assertThat(fields).isNotEmpty().allMatch(field -> !field.type().isBlank());
		}
	}

}
