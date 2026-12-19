package io.ontoaxis.dataconnection.integration;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.regex.Pattern;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.FeishuTokenDTO;
import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import io.ontoaxis.dataconnection.dto.RemoteDocumentDTO;
import io.ontoaxis.dataconnection.entity.RemoteAuthType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * 飞书云文档用户授权适配。仅从用户链接提取文档标识，授权和读取均走固定的飞书开放平台端点。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class FeishuClient {

	public static final String CALLBACK_PATH = "/api/dataconnection/data-source/feishu/callback";
	static final String TOKEN_ENDPOINT = "https://open.feishu.cn/open-apis/authen/v2/oauth/token";

	private static final String DOCUMENT_PATH = "https://open.feishu.cn/open-apis/docx/v1/documents/";

	private static final Pattern DOCUMENT = Pattern
		.compile("https://(?:[a-zA-Z0-9-]+\\.)?feishu\\.cn/docx/([a-zA-Z0-9_-]{5,128})/?");

	private static final SafeLogger LOG = SafeLogger.getLogger(FeishuClient.class);

	private final RemoteSourceClient remoteSourceClient;

	private final String appId;

	private final String appSecret;

	private final String redirectUri;

	private final JsonMapper json = new JsonMapper();

	/**
	 * 只使用部署方注册的飞书应用。
	 * @param remoteSourceClient 受控远程客户端
	 * @param appId 应用标识，留空关闭
	 * @param appSecret 应用密钥
	 * @param redirectUri 同源回调
	 */
	public FeishuClient(RemoteSourceClient remoteSourceClient,
			@Value("${ontoaxis.sources.feishu.app-id:}") String appId,
			@Value("${ontoaxis.sources.feishu.app-secret:}") String appSecret,
			@Value("${ontoaxis.sources.feishu.redirect-uri:}") String redirectUri) {
		this.remoteSourceClient = remoteSourceClient;
		this.appId = appId;
		this.appSecret = appSecret;
		this.redirectUri = redirectUri;
	}

	/**
	 * 限定回调协议和固定路径，只有本机开发可用 HTTP。
	 */
	private void checkConfiguration() {
		try {
			URI callback = URI.create(redirectUri);
			boolean local = "localhost".equals(callback.getHost()) || "127.0.0.1".equals(callback.getHost());
			if (!appId.isBlank() && !appSecret.isBlank() && callback.getHost() != null
					&& callback.getRawUserInfo() == null && callback.getRawFragment() == null
					&& callback.getRawQuery() == null && CALLBACK_PATH.equals(callback.getRawPath())
					&& ("https".equals(callback.getScheme()) || local && "http".equals(callback.getScheme())))
				return;
		}
		catch (IllegalArgumentException ex) {
			LOG.warn("飞书回调格式错误 stage=configuration", ex);
		}
		throw new BusinessException(503, "FEISHU_CONFIG", "请配置飞书应用和回调地址");
	}

	/**
	 * @param target 用户填写的飞书链接
	 * @return 新版云文档标识
	 */
	private String documentId(String target) {
		var match = DOCUMENT.matcher(target);
		if (!match.matches())
			throw new BusinessException(422, "FEISHU_LINK", "请填写飞书新版云文档的 /docx/ 链接");
		return match.group(1);
	}

	/**
	 * 申请文档只读及离线刷新权。
	 * @param target 当前文档链接
	 * @param state 随机防伪参数
	 * @param challenge PKCE 挑战值
	 * @return 固定飞书授权页地址
	 */
	public String authorize(String target, String state, String challenge) {
		checkConfiguration();
		documentId(target);
		remoteSourceClient.validateBase(TOKEN_ENDPOINT, null);
		return "https://accounts.feishu.cn/open-apis/authen/v1/authorize?response_type=code&client_id="
				+ RemoteAuthorization.form(appId) + "&redirect_uri=" + RemoteAuthorization.form(redirectUri)
				+ "&scope=docx%3Adocument%3Areadonly%20offline_access&state=" + state
				+ "&code_challenge_method=S256&code_challenge=" + challenge;
	}

	/**
	 * @param code 一次性授权码
	 * @param verifier 当前会话生成的校验串
	 * @return 待加密的授权
	 */
	public RemoteAuthDTO exchange(String code, String verifier) {
		checkConfiguration();
		Map<String, String> fields = Map.of("grant_type", "authorization_code", "client_id", appId, "client_secret",
				appSecret, "redirect_uri", redirectUri, "code", code, "code_verifier", verifier);
		return token(fields);
	}

	/**
	 * @param auth 解密后的飞书授权
	 * @return 需要替换旧密文的新授权
	 */
	public RemoteAuthDTO refresh(RemoteAuthDTO auth) {
		checkConfiguration();
		String refreshToken = decode(auth).refreshToken();
		Map<String, String> fields = Map.of("grant_type", "refresh_token", "client_id", appId, "client_secret",
				appSecret, "refresh_token", refreshToken);
		return token(fields);
	}

	/**
	 * 缺少离线授权时拒绝无法持续同步的来源。
	 * @param fields 飞书换码参数
	 * @return 完整的轮换凭据
	 */
	private RemoteAuthDTO token(Map<String, String> fields) {
		var data = remoteSourceClient.requestFeishuToken(fields);
		if (data == null || !data.isObject() || data.path("code").asInt(-1) != 0)
			throw denied("TOKEN_REFUSED");
		String access = data.path("access_token").asString("");
		String refresh = data.path("refresh_token").asString("");
		long ttl = data.path("expires_in").asLong(0);
		if (refresh.isBlank() || access.isBlank() || ttl <= 60 || ttl > 86400 * 365L
				|| !"bearer".equalsIgnoreCase(data.path("token_type").asString("")))
			throw denied("TOKEN_FIELDS");
		var token = new FeishuTokenDTO(access, refresh, Instant.now().getEpochSecond() + ttl);
		return new RemoteAuthDTO(RemoteAuthType.FEISHU, appId, json.writeValueAsString(token), null, null, null);
	}

	/**
	 * @param auth 当前应用的加密凭据解密结果
	 * @return 飞书用户凭据
	 */
	private FeishuTokenDTO decode(RemoteAuthDTO auth) {
		if (auth.type() != RemoteAuthType.FEISHU || !appId.equals(auth.principal()))
			throw denied("APP_CHANGED");
		return json.readValue(auth.secret(), FeishuTokenDTO.class);
	}

	/**
	 * @param auth 当前飞书授权
	 * @return 是否需要提前一分钟刷新
	 */
	public boolean expiring(RemoteAuthDTO auth) {
		return decode(auth).expiresAt() <= Instant.now().getEpochSecond() + 60;
	}

	/**
	 * @param target 已绑定文档
	 * @param auth 服务端持有的授权
	 * @return 不带平台响应包装的 UTF-8 正文
	 */
	public RemoteDocumentDTO fetch(String target, RemoteAuthDTO auth) {
		checkConfiguration();
		var bearer = new RemoteAuthDTO(RemoteAuthType.BEARER, null, decode(auth).accessToken(), null, null, null);
		var data = remoteSourceClient.fetchApi(DOCUMENT_PATH + documentId(target) + "/raw_content", "GET", Map.of(), "",
				bearer);
		if (data.path("code").asInt(-1) != 0)
			throw denied("DOCUMENT_REFUSED");
		var value = data.path("data").path("content");
		if (!value.isString())
			throw denied("DOCUMENT_FORMAT");
		byte[] bytes = value.asString().getBytes(StandardCharsets.UTF_8);
		RemoteSourceClient.validateDocument("text/plain", bytes);
		return new RemoteDocumentDTO("text/plain", bytes);
	}

	/**
	 * @param reason 受控失败分类
	 * @return 不回显原始消息的业务错误
	 */
	private BusinessException denied(String reason) {
		var failure = new BusinessException(424, "FEISHU_AUTH", "请重新登录飞书，并检查文档读取和离线访问权限");
		LOG.warn("飞书授权失败 stage=feishu reason={}", reason, failure);
		return failure;
	}

}
