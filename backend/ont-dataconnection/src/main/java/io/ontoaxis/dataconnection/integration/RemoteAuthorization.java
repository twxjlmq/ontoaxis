package io.ontoaxis.dataconnection.integration;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import io.ontoaxis.dataconnection.entity.RemoteAuthType;
import java.net.http.HttpRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * 组装受控 HTTPS 请求的授权头，禁止覆盖路由、传输和浏览器会话字段。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class RemoteAuthorization {

	private static final Set<String> RESERVED = Set.of("host", "connection", "content-length", "transfer-encoding",
			"upgrade", "expect", "keep-alive", "te", "trailer", "cookie", "cookie2", "set-cookie", "forwarded",
			"origin", "referer", "accept", "accept-encoding", "content-type", "user-agent", "x-real-ip",
			"x-original-url", "x-rewrite-url", "x-http-method-override", "via");

	private RemoteAuthorization() {
	}

	/** 按方式只接受对应字段，OAuth 令牌在受控端点即时获取。 */
	static void apply(HttpRequest.Builder request, RemoteAuthDTO auth, Function<RemoteAuthDTO, String> token) {
		if (auth == null)
			return;
		var type = auth.type();
		if (type == null)
			throw invalid();
		if (type != RemoteAuthType.OAUTH2 && (auth.tokenUrl() != null || auth.scope() != null))
			throw invalid();
		if (type != RemoteAuthType.BASIC && type != RemoteAuthType.OAUTH2 && auth.principal() != null)
			throw invalid();
		if (type != RemoteAuthType.CUSTOM && type != RemoteAuthType.API_KEY && auth.headers() != null)
			throw invalid();
		switch (type) {
			case FEISHU -> throw invalid();
			case NONE -> {
				if (auth.secret() != null)
					throw invalid();
			}
			case BASIC -> {
				if (blank(auth.principal()) || auth.principal().contains(":") || blank(auth.secret()))
					throw invalid();
				request.header("Authorization", basic(auth.principal(), auth.secret()));
			}
			case BEARER -> bearer(request, auth.secret());
			case OAUTH2 -> {
				if (blank(auth.principal()) || blank(auth.secret()) || blank(auth.tokenUrl()))
					throw invalid();
				if (auth.scope() != null && !auth.scope().matches("[\\x21\\x23-\\x5B\\x5D-\\x7E ]*"))
					throw invalid();
				bearer(request, token.apply(auth));
			}
			case CUSTOM, API_KEY -> {
				var headers = auth.headers();
				if (auth.secret() != null || headers == null || headers.isEmpty() || headers.size() > 8
						|| type == RemoteAuthType.API_KEY && headers.size() != 1)
					throw invalid();
				var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
				int bytes = 0;
				for (var entry : headers.entrySet()) {
					String name = entry.getKey();
					String value = entry.getValue();
					if (name == null || !name.matches("[A-Za-z][A-Za-z0-9_-]{0,63}") || !names.add(name))
						throw invalid();
					String key = name.toLowerCase(Locale.ROOT).replace('_', '-');
					if (RESERVED.contains(key) || key.startsWith("proxy-") || key.startsWith("sec-")
							|| key.startsWith("x-forwarded-") || key.startsWith("x-http-method"))
						throw invalid();
					if (value == null || value.isBlank() || !value.equals(value.strip())
							|| !value.matches("[ -~]{1,8192}"))
						throw invalid();
					bytes += name.length() + value.length();
					if (bytes > 16384)
						throw invalid();
					request.header(name, value);
				}
			}
		}
	}

	static String basic(String id, String password) {
		return "Basic " + Base64.getEncoder().encodeToString((id + ":" + password).getBytes(StandardCharsets.UTF_8));
	}

	static String form(String text) {
		return URLEncoder.encode(text, StandardCharsets.UTF_8);
	}

	private static void bearer(HttpRequest.Builder request, String token) {
		if (token == null || token.length() > 8192 || !token.matches("[a-zA-Z0-9._~+/-]+=*"))
			throw invalid();
		request.header("Authorization", "Bearer " + token);
	}

	private static boolean blank(String value) {
		return value == null || value.isBlank() || value.chars().anyMatch(Character::isISOControl);
	}

	private static BusinessException invalid() {
		return new BusinessException(400, "INVALID_SOURCE_AUTH", "请检查授权字段或自定义请求头");
	}

}
