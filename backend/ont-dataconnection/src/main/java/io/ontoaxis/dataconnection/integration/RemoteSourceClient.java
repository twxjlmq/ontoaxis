package io.ontoaxis.dataconnection.integration;

import io.ontoaxis.dataconnection.dto.RemoteDocumentDTO;
import java.util.Map;
import java.util.StringJoiner;
import java.nio.charset.StandardCharsets;
import tools.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Semaphore;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import io.ontoaxis.core.util.SafeLogger;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 受控 HTTPS 读取，统一限制目标、认证、响应大小和并发，不记录请求或响应正文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class RemoteSourceClient implements AutoCloseable {

	private static final SafeLogger LOG = SafeLogger.getLogger(RemoteSourceClient.class);

	private final Set<String> allowedHosts;

	private final HttpClient client = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(4))
		.followRedirects(HttpClient.Redirect.NEVER)
		.build();

	private final Semaphore capacity = new Semaphore(4);

	private final JsonMapper json = JsonMapper
		.builder(tools.jackson.core.json.JsonFactory.builder()
			.streamReadConstraints(tools.jackson.core.StreamReadConstraints.builder().maxNestingDepth(64).build())
			.build())
		.enable(tools.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
		.build();

	/**
	 * @param allowedHosts 由运维批准且控制解析的 HTTPS 主机名，不支持通配符。
	 */
	public RemoteSourceClient(@Value("${ontoaxis.sources.allowed-hosts:}") Set<String> allowedHosts) {
		this.allowedHosts = allowedHosts;
	}

	/**
	 * 拒绝未批准的主机、协议、端口和地址组件。
	 * @param address 批准范围内的 HTTPS 地址
	 * @param stage 请求阶段
	 * @return 已验证的目标
	 */
	private URI approved(String address, String stage) {
		URI uri;
		try {
			uri = URI.create(address);
		}
		catch (IllegalArgumentException e) {
			throw invalid(stage, "INVALID_URI", e);
		}
		if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getRawUserInfo() != null
				|| uri.getPort() != -1 && uri.getPort() != 443 || uri.getRawFragment() != null
				|| uri.getRawQuery() != null)
			throw invalid(stage, "INVALID_HTTPS_ENDPOINT", null);
		if (!allowedHosts.contains(uri.getHost().toLowerCase(Locale.ROOT)))
			throw invalid(stage, "HOST_NOT_ALLOWED", null);
		return uri;
	}

	/**
	 * 校验目标后才构造带凭据的请求，API 与在线文档共用认证和响应限制。
	 * @param address 批准范围内的 HTTPS 地址
	 * @param api 是否按 JSON 接口校验
	 * @param auth 来源授权，无需授权时为空
	 */
	public void verify(String address, boolean api, RemoteAuthDTO auth) {
		if (api)
			fetchApi(address, "GET", Map.of(), "", auth);
		else
			fetchDocument(address, auth);
	}

	/**
	 * API 基础地址可以没有 GET 路由。只校验地址与认证格式，不发起网络请求。
	 * @param address 批准范围内的 HTTPS 地址
	 * @param auth 来源授权，无需授权时为空
	 */
	public void validateBase(String address, RemoteAuthDTO auth) {
		var uri = approved(address, "resource");
		RemoteAuthorization.apply(HttpRequest.newBuilder(uri), auth, credential -> {
			approved(credential.tokenUrl(), "token");
			return "validation";
		});
	}

	/** 保留字段顺序，对参数名与值分别进行表单编码。 */
	private static String encodeFormFields(Map<String, String> fields) {
		StringJoiner encoded = new StringJoiner("&");
		fields.forEach((key, value) -> {
			String name = RemoteAuthorization.form(key);
			String content = RemoteAuthorization.form(value);
			encoded.add(name + "=" + content);
		});
		return encoded.toString();
	}

	/**
	 * 飞书换码只使用内置端点，共用受信主机、并发、时限及禁止跳转策略。
	 * @param fields 授权码或刷新令牌表单
	 * @return 不对外暴露的飞书响应
	 */
	JsonNode requestFeishuToken(Map<String, String> fields) {
		var uri = approved(FeishuClient.TOKEN_ENDPOINT, "feishuToken");
		if (!capacity.tryAcquire())
			throw new BusinessException(429, "SOURCE_BUSY", "远程请求繁忙");
		try {
			String body = encodeFormFields(fields);
			var request = HttpRequest.newBuilder(uri)
				.timeout(Duration.ofSeconds(6))
				.header("Content-Type", "application/x-www-form-urlencoded")
				.header("Accept", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body))
				.build();
			var response = client.send(request,
					HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), 65536));
			LOG.trace("飞书换取令牌 stage=feishuToken httpStatus={} bytes={}", response.statusCode(), response.body().length);
			if (response.statusCode() >= 500)
				throw unavailable("feishuToken", "HTTP_STATUS", response.statusCode(), null);
			if (response.statusCode() != 200)
				throw denied("feishuToken", "HTTP_STATUS", response.statusCode(), null);
			return json.readTree(response.body());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw unavailable("feishuToken", "INTERRUPTED", 0, ex);
		}
		catch (IOException | tools.jackson.core.JacksonException ex) {
			throw unavailable("feishuToken", "TOKEN_RESPONSE", 0, ex);
		}
		finally {
			capacity.release();
		}
	}

	/**
	 * 限定为已校验的在线文档直链，返回不带参数的媒体类型。
	 * @param address 批准范围内的 HTTPS 地址
	 * @param auth 来源授权，无需授权时为空
	 * @return 原始字节及媒体类型
	 */
	public RemoteDocumentDTO fetchDocument(String address, RemoteAuthDTO auth) {
		var result = exchange(approved(address, "resource"), false, "GET", "", auth);
		validateDocument(result.contentType(), result.bytes());
		return result;
	}

	/**
	 * 请求方法只允许 GET 和显式的 JSON POST。路径由接口配置层在来源地址下解析，查询参数逐项编码。
	 * @param address 批准范围内的 HTTPS 地址
	 * @param method GET 或 POST
	 * @param query 逐项编码的查询参数
	 * @param body JSON 请求体，GET 时为空
	 * @param auth 来源授权，无需授权时为空
	 * @return 验证后的 JSON 对象或数组
	 */
	public JsonNode fetchApi(String address, String method, Map<String, String> query, String body,
			RemoteAuthDTO auth) {
		var uri = approved(address, "resource");
		if (!"GET".equals(method) && !"POST".equals(method))
			throw invalid("resource", "INVALID_METHOD", null);
		if (query != null && !query.isEmpty()) {
			String params = encodeFormFields(query);
			if (params.length() > 8192)
				throw invalid("resource", "QUERY_LIMIT", null);
			uri = URI.create(uri.toASCIIString() + "?" + params);
		}
		var result = exchange(uri, true, method, body, auth);
		return parseApi(result.contentType(), result.bytes());
	}

	/**
	 * 限制并发和响应体大小，拒绝重定向与授权回显。
	 * @param uri 已验证的资源目标
	 * @param api 是否按 JSON 接口校验
	 * @param method GET 或 POST
	 * @param body JSON 请求体，GET 时为空
	 * @param auth 来源授权，无需授权时为空
	 * @return 成功响应的原始内容
	 */
	private RemoteDocumentDTO exchange(URI uri, boolean api, String method, String body, RemoteAuthDTO auth) {
		if (!capacity.tryAcquire()) {
			var failure = new BusinessException(429, "SOURCE_BUSY", "同时访问的远程来源过多");
			LOG.warn("远程请求并发已满 stage=admission code=SOURCE_BUSY", failure);
			throw failure;
		}
		var receiver = new RemoteBodySubscriber();
		try {
			var request = HttpRequest.newBuilder(uri)
				.timeout(Duration.ofSeconds(10))
				.header("Accept", api ? "application/json" : "text/plain, text/markdown, text/csv, application/pdf")
				.GET();
			if ("POST".equals(method)) {
				String content = body == null ? "" : body;
				if (content.getBytes(StandardCharsets.UTF_8).length > 65536)
					throw invalid("resource", "BODY_LIMIT", null);
				request.header("Content-Type", "application/json")
					.POST(HttpRequest.BodyPublishers.ofString(content, StandardCharsets.UTF_8));
			}
			LOG.debug("准备远程请求 method={} api={} authType={}", method, api, auth == null ? "NONE" : auth.type());
			RemoteAuthorization.apply(request, auth, this::accessToken);
			var sent = request.build();
			var response = client.send(sent, info -> receiver);
			LOG.trace("远程请求收到响应 stage=resource httpStatus={} bytes={}", response.statusCode(), response.body().length);
			if (response.statusCode() == 401 || response.statusCode() == 403)
				throw denied("resource", "HTTP_STATUS", response.statusCode(), null);
			if (response.statusCode() != 200)
				throw unavailable("resource", "HTTP_STATUS", response.statusCode(), null);
			String type = response.headers().firstValue("Content-Type").orElse("").split(";", 2)[0].strip()
				.toLowerCase(Locale.ROOT);
			if (response.body().length == 0)
				throw sizeError(null);
			rejectEcho(auth, sent, response.body(), api);
			return new RemoteDocumentDTO(type, response.body());
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw unavailable("resource", e.getClass().getSimpleName(), 0, e);
		}
		catch (IOException e) {
			if (receiver.exceeded())
				throw sizeError(e);
			throw unavailable("resource", e.getClass().getSimpleName(), 0, e);
		}
		finally {
			capacity.release();
		}
	}

	/**
	 * 仅支持客户端凭据模式和 client_secret_basic，不持久化访问令牌。
	 * @param auth 来源授权，无需授权时为空
	 * @return 本次授权使用的临时令牌
	 */
	private String accessToken(RemoteAuthDTO auth) {
		String body = "grant_type=client_credentials";
		if (auth.scope() != null && !auth.scope().isBlank())
			body += "&scope=" + RemoteAuthorization.form(auth.scope().strip());
		var request = HttpRequest.newBuilder(approved(auth.tokenUrl(), "token"))
			.timeout(Duration.ofSeconds(6))
			.header("Accept", "application/json")
			.header("Content-Type", "application/x-www-form-urlencoded")
			.header("Authorization",
					RemoteAuthorization.basic(RemoteAuthorization.form(auth.principal()),
							RemoteAuthorization.form(auth.secret())))
			.POST(HttpRequest.BodyPublishers.ofString(body))
			.build();
		try {
			var response = client.send(request,
					HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), 65536));
			LOG.trace("远程请求收到响应 stage=token httpStatus={} bytes={}", response.statusCode(), response.body().length);
			if (response.statusCode() != 200)
				throw denied("token", "HTTP_STATUS", response.statusCode(), null);
			var data = json.readTree(response.body());
			if (data == null || !data.path("access_token").isString()
					|| !"Bearer".equalsIgnoreCase(data.path("token_type").asString("")))
				throw denied("token", "INVALID_TOKEN_RESPONSE", response.statusCode(), null);
			return data.get("access_token").asString();
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw unavailable("token", e.getClass().getSimpleName(), 0, e);
		}
		catch (tools.jackson.core.JacksonException e) {
			// 仅 HTTP 200 会进入令牌响应解析。
			throw denied("token", "INVALID_TOKEN_RESPONSE", 200, e);
		}
		catch (IOException e) {
			throw denied("token", e.getClass().getSimpleName(), 0, e);
		}
	}

	/**
	 * 报告授权失败，屏蔽远端错误正文。
	 * @param stage 请求阶段
	 * @param reason 受控失败分类
	 * @param status 远端响应状态，未收到时为零
	 * @param cause 底层异常，可为空
	 * @return 统一授权异常
	 */
	private static BusinessException denied(String stage, String reason, int status, Throwable cause) {
		var failure = new BusinessException(424, "SOURCE_AUTH_FAILED", "远程授权失败，请核对凭据、令牌地址和访问范围", cause);
		LOG.warn("远程授权失败 stage={} code=SOURCE_AUTH_FAILED reason={} httpStatus={}", stage, reason, status, failure);
		return failure;
	}

	/**
	 * 避免将登录页或错误页当成可读取的接口或文档。
	 * @param type 不含参数的媒体类型
	 * @param data 有界的原始响应
	 */
	static void validateDocument(String type, byte[] data) {
		if ("application/pdf".equals(type) && data.length > 5
				&& new String(data, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-"))
			return;
		if (Set.of("text/plain", "text/markdown", "text/csv").contains(type)) {
			try {
				var text = java.nio.charset.StandardCharsets.UTF_8.newDecoder()
					.decode(java.nio.ByteBuffer.wrap(data))
					.toString();
				if (!text.isBlank() && text.indexOf(0) < 0)
					return;
			}
			catch (java.nio.charset.CharacterCodingException ex) {
				throw invalidContent("INVALID_DOCUMENT", ex);
			}
		}
		throw invalidContent("INVALID_DOCUMENT", null);
	}

	/**
	 * 校验有界响应，API 只接受 JSON 对象或数组。
	 * @param api 是否按 JSON 接口校验
	 * @param type 不含参数的媒体类型
	 * @param data 有界的原始响应
	 */
	public void validateContent(boolean api, String type, byte[] data) {
		if (!api) {
			validateDocument(type, data);
			return;
		}
		parseApi(type, data);
	}

	/**
	 * 将超限和空响应与连接故障区分，禁止保留截断的响应。
	 * @param cause 接收中断原因，空响应时为空
	 * @return 可供调用方展示的错误
	 */
	private static BusinessException sizeError(Throwable cause) {
		var failure = new BusinessException(413, "SOURCE_SIZE", "远程内容为空或超过 4 MiB", cause);
		LOG.warn("远程响应大小不符合要求 stage=content code=SOURCE_SIZE", failure);
		return failure;
	}

	/**
	 * 拒绝原样回显认证值的响应。短值仅做整值比较，避免短密码或自定义头误伤普通文档。
	 * @param auth 来源授权，匿名时为空
	 * @param request 实际发送的请求，含即时取得的令牌
	 * @param bytes 有界响应
	 * @param api JSON 响应在解码转义后逐值检查
	 */
	void rejectEcho(RemoteAuthDTO auth, HttpRequest request, byte[] bytes, boolean api) {
		if (auth == null)
			return;
		var secrets = new java.util.HashSet<String>();
		if (auth.secret() != null)
			secrets.add(auth.secret());
		if (auth.headers() != null)
			secrets.addAll(auth.headers().values());
		request.headers()
			.firstValue("Authorization")
			.ifPresent(value -> secrets.add(value.substring(value.indexOf(' ') + 1)));
		if (secrets.isEmpty())
			return;
		if (!api) {
			checkValue(new String(bytes, StandardCharsets.UTF_8), secrets);
			return;
		}
		try (var parser = json.createParser(bytes)) {
			while (parser.nextToken() != null) {
				if (parser.currentToken() == tools.jackson.core.JsonToken.VALUE_STRING
						|| parser.currentToken() == tools.jackson.core.JsonToken.PROPERTY_NAME)
					checkValue(parser.getString(), secrets);
			}
		}
		catch (tools.jackson.core.JacksonException ex) {
			throw invalidContent("INVALID_API_RESPONSE", ex);
		}
	}

	/**
	 * 嵌入内容的长密钥与单独返回的凭据都禁止进入预览和快照。
	 * @param text 单个响应值
	 * @param secrets 本次授权的敏感值
	 */
	private static void checkValue(String text, Set<String> secrets) {
		if (secrets.contains(text)
				|| secrets.stream().anyMatch(secret -> secret.length() >= 8 && text.contains(secret)))
			throw invalidContent("AUTH_ECHO", null);
	}

	/**
	 * 校验 JSON 媒体类型和根节点。
	 * @param type 不含参数的媒体类型
	 * @param data 有界的原始响应
	 * @return 受限的响应树
	 */
	private JsonNode parseApi(String type, byte[] data) {
		if (type.equals("application/json") || type.endsWith("+json")) {
			try {
				var node = json.readTree(data);
				if (node != null && (node.isObject() || node.isArray()))
					return node;
			}
			catch (tools.jackson.core.JacksonException ex) {
				throw invalidContent("INVALID_API_RESPONSE", ex);
			}
		}
		throw invalidContent("INVALID_API_RESPONSE", null);
	}

	/**
	 * 记录不含原文的格式错误。
	 * @param reason 受控失败分类
	 * @param cause 底层异常，可为空
	 * @return 内容异常
	 */
	private static BusinessException invalidContent(String reason, Throwable cause) {
		var failure = new BusinessException(415, "SOURCE_FORMAT", "远程内容类型或格式不符", cause);
		LOG.warn("远程内容校验失败 stage=content code=SOURCE_FORMAT reason={}", reason, failure);
		return failure;
	}

	/**
	 * 记录固定分类的地址错误。
	 * @param stage 请求阶段
	 * @param reason 受控失败分类
	 * @param cause 底层异常，可为空
	 * @return 地址异常
	 */
	private static BusinessException invalid(String stage, String reason, Throwable cause) {
		var failure = new BusinessException(422, "SOURCE_ADDRESS", "请输入已批准的 HTTPS 直链", cause);
		LOG.warn("远程目标被拒绝 stage={} code=SOURCE_ADDRESS reason={}", stage, reason, failure);
		return failure;
	}

	/**
	 * 区分网络异常和远端响应故障。
	 * @param stage 请求阶段
	 * @param reason 受控失败分类
	 * @param status 远端响应状态，未收到时为零
	 * @param cause 底层异常，可为空
	 * @return 远程访问异常
	 */
	private static BusinessException unavailable(String stage, String reason, int status, Throwable cause) {
		var failure = new BusinessException(503, "SOURCE_UNAVAILABLE", "远程来源不可用", cause);
		LOG.error("远程请求失败 stage={} code=SOURCE_UNAVAILABLE reason={} httpStatus={}", stage, reason, status, failure);
		return failure;
	}

	@Override
	public void close() {
		client.close();
	}

}
