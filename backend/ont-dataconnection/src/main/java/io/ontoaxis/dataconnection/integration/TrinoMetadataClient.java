package io.ontoaxis.dataconnection.integration;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.concurrent.Semaphore;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.config.TrinoProperties;
import io.ontoaxis.dataconnection.dto.CatalogDTO;
import io.ontoaxis.dataconnection.dto.SourceMetadataDTO;
import io.ontoaxis.dataconnection.dto.SourceSampleDTO;
import io.ontoaxis.dataconnection.dto.QueryResultDTO;
import org.jooq.SQL;
import org.jooq.SQLDialect;
import org.jooq.Select;
import org.jooq.Table;
import org.jooq.impl.DSL;
import io.ontoaxis.core.util.SafeLogger;
import org.slf4j.event.Level;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 执行受控目录、元数据、限量样例和规则编译器查询，禁止任意查询和跨地址轮询。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class TrinoMetadataClient implements AutoCloseable {

	private static final SafeLogger LOG = SafeLogger.getLogger(TrinoMetadataClient.class);

	/**
	 * 区分响应结构及安全的日志阶段，避免从 SQL 提取操作名。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private enum Operation {

		CREATE, DROP, SCHEMAS, TABLES, COLUMNS, SAMPLE, PIPELINE

	}

	private final HttpClient client = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(4))
		.followRedirects(HttpClient.Redirect.NEVER)
		.build();

	private final JsonMapper mapper = JsonMapper.builder()
		.enable(tools.jackson.databind.DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
		.build();

	private final Semaphore capacity = new Semaphore(4);

	private final TrinoProperties properties;

	private final DataReadProperties dataReadProperties;

	private final String token;

	public TrinoMetadataClient(TrinoProperties properties, @Value("${ontoaxis.trino.token:}") String token,
			DataReadProperties dataReadProperties) {
		this.dataReadProperties = dataReadProperties;
		this.properties = properties;
		this.token = token;
		if (!token.isBlank()
				&& (properties.coordinator() == null || !"https".equals(properties.coordinator().getScheme())))
			throw new IllegalArgumentException("Trino 身份凭据只能通过 HTTPS 发送");
	}

	/**
	 * 仅供原来由部署方维护的静态目录使用。
	 * @param catalog 配置中的目录
	 * @param schema 模式或空字符串
	 * @param table 表名或空字符串
	 * @return 可见的元数据
	 */
	public List<SourceMetadataDTO> browse(String catalog, String schema, String table) {
		this.properties.require(catalog);
		return browse(catalog, schema, table, "", "", null);
	}

	/**
	 * 目录属性仅记录凭据名，账号和密码通过查询请求头传入。
	 * @param binding 服务端分配的目录
	 * @param jdbcUrl 经连接器构造的地址
	 */
	public void install(CatalogDTO binding, String jdbcUrl) {
		String id = managedId(binding.catalog());
		var connector = DatabaseConnector.require(binding.connector());
		// Trino 484 会把连接器名上的双引号视作名称的一部分，只对枚举中的插件名使用无引号标识符。
		var sql = DSL.sql(
				"CREATE CATALOG {0} USING {1} WITH (\"connection-url\" = {2}, \"user-credential-name\" = {3}, \"password-credential-name\" = {4})",
				DSL.quotedName(id), DSL.unquotedName(connector.code()), DSL.inline(jdbcUrl), DSL.inline(id + "_user"),
				DSL.inline(id + "_password"));
		executeTrinoStatement(id, Operation.CREATE, DSL.using(SQLDialect.DEFAULT).renderInlined(sql),
				System.nanoTime() + Duration.ofSeconds(10).toNanos(), "");
	}

	/**
	 * @param catalog 本次创建的临时目录或未成功保存的目录
	 */
	public void drop(String catalog) {
		String id = managedId(catalog);
		executeTrinoStatement(id, Operation.DROP,
				DSL.using(SQLDialect.DEFAULT).render(DSL.sql("DROP CATALOG {0}", DSL.quotedName(id))),
				System.nanoTime() + Duration.ofSeconds(10).toNanos(), "");
	}

	/** 拒绝操作平台初始目录与已有配置。 */
	private String managedId(String id) {
		if (!id.matches("oa_(test|src)_[0-9a-f]{32}") || properties.catalogs().containsKey(id))
			throw new BusinessException(400, "INVALID_CATALOG", "无效的动态目录");
		return id;
	}

	/**
	 * @param binding 已授权的动态目录及浏览范围
	 * @param schema 模式名
	 * @param table 表名
	 * @param credentials 仅供本次调用的凭据头
	 * @return 可见结构
	 */
	public List<SourceMetadataDTO> browseDynamic(CatalogDTO binding, String schema, String table, String credentials) {
		return browse(managedId(binding.catalog()), schema, table, credentials, binding.databaseFilter(), null);
	}

	/** 仅选择服务端返回的前五十个字段，沿用库表范围校验和统一时限。 */
	public SourceSampleDTO sample(CatalogDTO binding, String schema, String table, String credentials) {
		if (schema.isBlank() || table.isBlank())
			throw new BusinessException(400, "INVALID_METADATA_PATH", "请选择库和表");
		String catalog = binding.catalog();
		if (binding.connector() == null)
			this.properties.require(catalog);
		else
			catalog = managedId(catalog);
		TrinoSampleCollector sample = new TrinoSampleCollector();
		browse(catalog, schema, table, credentials, binding.databaseFilter(), sample);
		return sample.result();
	}

	/** 根据服务端目录和上一级实际返回的名称浏览对象，限制整个调用耗时。 */
	private List<SourceMetadataDTO> browse(String catalog, String schema, String table, String credentials,
			String databaseFilter, TrinoSampleCollector sample) {
		if (schema.length() > 256 || table.length() > 256 || schema.isEmpty() && !table.isEmpty())
			throw new BusinessException(400, "INVALID_METADATA_PATH", "请按库、表顺序选择元数据");
		if (!this.capacity.tryAcquire()) {
			var failure = new BusinessException(429, "TRINO_BUSY", "元数据查询繁忙，请稍后重试");
			LOG.warn("元数据并发已满 catalog={} code=TRINO_BUSY", catalog, failure);
			throw failure;
		}
		try {
			long deadline = System.nanoTime() + Duration.ofSeconds(24).toNanos();
			var dialect = DSL.using(SQLDialect.DEFAULT);
			String schemasSql = dialect.render(DSL.sql("SHOW SCHEMAS FROM {0}", DSL.quotedName(catalog)));
			var schemas = executeTrinoStatement(catalog, Operation.SCHEMAS, schemasSql, deadline, credentials).stream()
				.filter(row -> !"information_schema".equalsIgnoreCase(row.name()))
				// 列库、查表和查字段共用同一范围，直接指定其他库也不能绕过。
				.filter(row -> databaseFilter.isEmpty() || databaseFilter.equals(row.name()))
				.toList();
			if (schema.isEmpty() && table.isEmpty())
				return schemas;
			ensurePresent(schemas, schema);
			String tablesSql = dialect.render(DSL.sql("SHOW TABLES FROM {0}", DSL.quotedName(catalog, schema)));
			var tables = executeTrinoStatement(catalog, Operation.TABLES, tablesSql, deadline, credentials);
			if (table.isEmpty())
				return tables;
			ensurePresent(tables, table);
			String fieldsSql = dialect.render(DSL.sql("SHOW COLUMNS FROM {0}", DSL.quotedName(catalog, schema, table)));
			var fields = executeTrinoStatement(catalog, Operation.COLUMNS, fieldsSql, deadline, credentials);
			if (sample == null || fields.isEmpty())
				return fields;
			var selected = fields.stream().limit(50).toList();
			var projection = selected.stream().map(field -> DSL.field(DSL.quotedName(field.name()))).toList();
			Table<?> sourceTable = DSL.table(DSL.quotedName(catalog, schema, table));
			Select<?> query = dialect.select(projection).from(sourceTable);
			SQL limitedQuery = DSL.sql("{0} LIMIT 20", query);
			String sql = dialect.render(limitedQuery);
			sample.select(selected);
			executeTrinoStatement(catalog, Operation.SAMPLE, sql, deadline, credentials, sample, null);
			return selected;
		}
		finally {
			this.capacity.release();
		}
	}

	private void ensurePresent(List<SourceMetadataDTO> items, String name) {
		if (name.isBlank() || name.length() > 256 || items.stream().noneMatch(item -> item.name().equals(name)))
			throw new BusinessException(404, "METADATA_CHANGED", "对象不存在或不可访问，请重新浏览");
	}

	/** 处理 Trino 直接结果协议，对响应大小、轮询次数和记录数量分别设限。 */
	private List<SourceMetadataDTO> executeTrinoStatement(String catalog, Operation operation, String sql,
			long deadline, String credentials) {
		return executeTrinoStatement(catalog, operation, sql, deadline, credentials, null, null);
	}

	/**
	 * 只接受服务端规则编译器的查询。Trino EXECUTE IMMEDIATE 使用独立的 USING 参数， 由 jOOQ 渲染字符串字面量，参数内容不参与 SQL
	 * 模板解析。
	 * @param sql 已验证的只读 SQL 模板
	 * @param parameters 编译器按占位符顺序收集的值
	 * @param limit 返回上限
	 * @param credentials 仅用于本请求的目录凭据
	 * @param validate 仅验证计划，不读取结果行
	 * @param batchSize 每次交付的行数上限
	 * @param consumer 为空时只允许限量预览
	 * @return 额外一行用于识别是否截断
	 */
	public QueryResultDTO query(String sql, List<String> parameters, int limit, String credentials, boolean validate,
			int batchSize, Consumer<List<List<String>>> consumer) {
		if (limit < 1 || limit > (consumer == null ? 500 : this.dataReadProperties.maxRows()) || batchSize < 1
				|| batchSize > 500 || sql.length() > 256000 || parameters.size() > 1000
				|| !sql.stripLeading().matches("(?is)^(SELECT|WITH)\\s+.*") || sql.indexOf(';') >= 0) {
			throw new BusinessException(422, "INVALID_PLAN", "清洗计划无效或超出执行限制");
		}
		if (!this.capacity.tryAcquire())
			throw new BusinessException(429, "TRINO_BUSY", "查询繁忙，请稍后重试");
		try {
			var dialect = DSL.using(SQLDialect.DEFAULT);
			String bounded = sql + "\nLIMIT " + (limit + 1);
			// EXPLAIN 包住整条带 USING 的语句，否则 Trino 在绑定前检查模板的参数数目。
			String statement = (validate ? "EXPLAIN (TYPE VALIDATE) " : "") + "EXECUTE IMMEDIATE "
					+ dialect.renderInlined(DSL.inline(bounded));
			if (!parameters.isEmpty()) {
				statement += " USING " + String.join(", ",
						parameters.stream().map(value -> dialect.renderInlined(DSL.inline(value))).toList());
			}
			var rows = new TrinoQueryCollector(limit, batchSize,
					consumer == null ? 2_000_000 : this.dataReadProperties.maxBatchCharacters(), consumer);
			executeTrinoStatement("pipeline", Operation.PIPELINE, statement, System.nanoTime()
					+ Duration.ofSeconds(consumer == null ? 24 : this.dataReadProperties.timeoutSeconds()).toNanos(),
					credentials, null, rows);
			return rows.result();
		}
		finally {
			this.capacity.release();
		}
	}

	private List<SourceMetadataDTO> executeTrinoStatement(String catalog, Operation operation, String sql,
			long deadline, String credentials, TrinoSampleCollector sample, TrinoQueryCollector query) {
		boolean columns = operation == Operation.COLUMNS;
		boolean ddl = operation == Operation.CREATE || operation == Operation.DROP;
		long start = System.nanoTime();
		int status = 0;
		String reason = "REQUEST";
		String hint = null;
		boolean interrupted = false;
		LOG.debug("开始执行 Trino 请求 catalog={} stage={}", catalog, operation);
		var items = new ArrayList<SourceMetadataDTO>();
		URI next = null;
		int pages = 0;
		boolean batched = query != null && query.batched();
		int maxPages = batched ? this.dataReadProperties.maxPages() : 80;
		String session = "query_max_run_time=" + (batched ? this.dataReadProperties.timeoutSeconds() : 25) + "s";
		if (query != null)
			session += ",query_max_scan_physical_bytes=1GB";
		try {
			do {
				long remaining = deadline - System.nanoTime();
				if (remaining <= 0 || pages >= maxPages) {
					reason = remaining <= 0 ? "DEADLINE" : "PAGE_LIMIT";
					throw unavailable();
				}
				pages++;
				status = 0;
				reason = "REQUEST";
				var builder = request(next == null ? this.properties.coordinator().resolve("/v1/statement") : next)
					.timeout(Duration.ofNanos(remaining));
				if (next == null && !credentials.isEmpty())
					builder.header("X-Trino-Extra-Credential", credentials);
				if (next == null)
					builder.header("Content-Type", "text/plain; charset=utf-8")
						.header("X-Trino-Session", session)
						.POST(HttpRequest.BodyPublishers.ofString(sql));
				var response = this.client.send(builder.build(),
						HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), 4194304));
				status = response.statusCode();
				LOG.trace("收到 Trino 分页 catalog={} stage={} page={} httpStatus={} bytes={}", catalog, operation, pages,
						status, response.body().length);
				reason = "HTTP_STATUS";
				if (status == 401 || status == 403)
					throw denied();
				if (status != 200)
					throw unavailable();
				reason = "INVALID_RESPONSE";
				JsonNode page = this.mapper.readTree(response.body());
				if (!page.isObject() || !page.path("id").isString())
					throw unavailable();
				if (page.hasNonNull("error")) {
					JsonNode error = page.path("error");
					reason = queryFailure(error);
					hint = failureHint(error);
					if (reason.equals("PERMISSION_DENIED") || reason.equals("ACCESS_DENIED"))
						throw denied();
					if (reason.endsWith("_NOT_FOUND"))
						throw new BusinessException(404, "TRINO_OBJECT_MISSING", "连接目录或对象不存在");
					if (query != null && "USER_ERROR".equals(error.path("errorType").asString("")))
						throw new BusinessException(422, "PIPELINE_QUERY_FAILED", "清洗查询执行失败，请核对字段类型、转换规则和参数");
					throw unavailable();
				}
				reason = "INVALID_NEXT_URI";
				next = page.hasNonNull("nextUri") ? checkedUri(page.get("nextUri").asString()) : null;
				if (!ddl && page.hasNonNull("data")) {
					reason = "INVALID_DATA";
					if (query != null)
						query.append(page.get("data"));
					else if (sample != null)
						appendSample(page.get("data"), sample);
					else
						appendRows(page.get("data"), columns, items);
				}
			}
			while (next != null);
			LOG.debug("Trino 请求完成 catalog={} stage={} pages={} rows={} elapsedMs={}", catalog, operation, pages,
					query != null ? query.size() : sample == null ? items.size() : sample.size(),
					(System.nanoTime() - start) / 1_000_000);
			return items;
		}
		catch (InterruptedException | IOException | RuntimeException ex) {
			interrupted = ex instanceof InterruptedException;
			BusinessException failure = ex instanceof BusinessException business ? business : unavailable(ex);
			if ("METADATA_LIMIT".equals(failure.code()))
				reason = "ROW_LIMIT";
			if ("BATCH_DELIVERY_FAILED".equals(failure.code()))
				reason = "CONSUMER";
			Level level = operation == Operation.DROP || interrupted || !"TRINO_UNAVAILABLE".equals(failure.code())
					? Level.WARN : Level.ERROR;
			if (ex instanceof java.net.ConnectException)
				hint = "应用无法连接 Trino 协调器，请检查协调器服务和地址";
			if (ex instanceof java.net.http.HttpTimeoutException)
				hint = "应用等待 Trino 协调器响应超时";
			LOG.log(level,
					"Trino 请求失败 catalog={} stage={} page={} httpStatus={} code={} reason={} cause={} elapsedMs={} hint={}",
					catalog, operation, pages, status, failure.code(), reason, ex,
					(System.nanoTime() - start) / 1_000_000, hint == null ? "-" : hint);
			throw failure;
		}
		finally {
			if (next != null)
				cancel(next, catalog);
			if (interrupted)
				Thread.currentThread().interrupt();
		}
	}

	/** 远端错误原文可能包含 JDBC 地址、账号或 SQL，仅采纳已知分类。 */
	private String queryFailure(JsonNode error) {
		String code = error.path("errorName").asString("");
		return switch (code) {
			case "PERMISSION_DENIED", "ACCESS_DENIED", "CATALOG_NOT_FOUND", "SCHEMA_NOT_FOUND", "TABLE_NOT_FOUND",
					"CONNECTION_ERROR", "JDBC_ERROR", "GENERIC_INTERNAL_ERROR", "NOT_SUPPORTED",
					"INVALID_CATALOG_PROPERTY", "CATALOG_ALREADY_EXISTS", "QUERY_TIME_LIMIT_EXCEEDED" ->
				code;
			default -> "QUERY_FAILED";
		};
	}

	/** 仅从 Trino 的有限层级异常类型中提取诊断线索，避免打印含凭据的远端消息。 */
	private String failureHint(JsonNode error) {
		JsonNode cause = error.path("failureInfo");
		for (int depth = 0; depth < 8 && cause.isObject(); depth++, cause = cause.path("cause")) {
			String type = cause.path("type").asString("");
			String hint = switch (type) {
				case "java.net.UnknownHostException" -> "Trino 无法解析目标主机，请检查其运行环境中的 DNS";
				case "java.net.ConnectException" -> "Trino 建立连接失败，请核对目标端口、数据库监听地址和网络可达性";
				case "java.net.SocketTimeoutException" -> "Trino 连接或读取超时，请检查网络和数据库负载";
				case "javax.net.ssl.SSLHandshakeException" -> "TLS 握手失败，请核对数据库证书和加密配置";
				case "java.sql.SQLInvalidAuthorizationSpecException" -> "数据库拒绝认证，请核对账号、密码和允许登录的来源主机";
				default -> null;
			};
			if (hint != null)
				return type + " " + hint;
		}
		return null;
	}

	/**
	 * 校验本页结构与跨页行数限制，再统计有效样例。
	 * @param data Trino 当前响应页
	 * @param sample 本次预览专有的收集器
	 */
	private void appendSample(JsonNode data, TrinoSampleCollector sample) {
		if (!data.isArray())
			throw unavailable();
		for (JsonNode values : data) {
			if (!values.isArray() || values.size() != sample.width() || sample.size() >= 20)
				throw unavailable();
			sample.append(values);
		}
	}

	/** 限制跨页记录总数，只接收元数据名称和可选列类型。 */
	private void appendRows(JsonNode data, boolean columns, List<SourceMetadataDTO> items) {
		if (!data.isArray())
			throw unavailable();
		for (JsonNode row : data) {
			if (items.size() >= 10000)
				throw new BusinessException(413, "METADATA_LIMIT", "元数据数量超过限制");
			if (!row.isArray() || !row.path(0).isString() || columns && !row.path(1).isString())
				throw unavailable();
			String name = row.get(0).asString();
			String type = columns ? row.get(1).asString() : "";
			if (name.isBlank() || name.length() > 256 || type.length() > 2048)
				throw unavailable();
			items.add(new SourceMetadataDTO(name, type));
		}
	}

	private HttpRequest.Builder request(URI uri) {
		var builder = HttpRequest.newBuilder(uri)
			.header("X-Trino-User", "ontoaxis")
			.header("X-Trino-Source", "ontoaxis-metadata");
		if (!this.token.isBlank())
			builder.header("Authorization", "Bearer " + this.token);
		return builder;
	}

	/** 只允许当前协调器的查询分页路径，拒绝重定向和外部地址。 */
	private URI checkedUri(String value) {
		URI uri = URI.create(value);
		URI origin = this.properties.coordinator();
		if (!origin.getScheme().equalsIgnoreCase(uri.getScheme())
				|| !origin.getRawAuthority().equalsIgnoreCase(uri.getRawAuthority()) || uri.getFragment() != null
				|| !uri.getRawPath().matches("/v1/statement/(queued|executing)/[a-zA-Z0-9_/-]+"))
			throw unavailable();
		return uri;
	}

	private void cancel(URI uri, String catalog) {
		try {
			var response = this.client.send(request(uri).timeout(Duration.ofSeconds(1)).DELETE().build(),
					HttpResponse.BodyHandlers.discarding());
			LOG.debug("取消未完成的 Trino 查询 catalog={} httpStatus={}", catalog, response.statusCode());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			LOG.warn("取消 Trino 查询被中断 catalog={}", catalog, ex);
		}
		catch (IOException | RuntimeException ex) {
			LOG.warn("Trino 查询取消失败，等待服务端超时 catalog={} cause={}", catalog, ex);
		}
	}

	private BusinessException unavailable() {
		return unavailable(null);
	}

	private BusinessException unavailable(Throwable cause) {
		return new BusinessException(503, "TRINO_UNAVAILABLE", "连接失败，请检查 Trino、源地址及认证配置", cause);
	}

	private BusinessException denied() {
		return new BusinessException(502, "TRINO_ACCESS_DENIED", "Trino 拒绝访问，请检查认证和目录权限");
	}

	@Override
	public void close() {
		this.client.shutdownNow();
	}

}
