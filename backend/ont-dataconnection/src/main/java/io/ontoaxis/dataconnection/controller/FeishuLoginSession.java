package io.ontoaxis.dataconnection.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;
import java.util.UUID;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import io.ontoaxis.dataconnection.dto.ResourceBindingDTO;
import io.ontoaxis.dataconnection.entity.RemoteAuthType;
import io.ontoaxis.dataconnection.integration.FeishuClient;
import io.ontoaxis.dataconnection.integration.SourceCredentials;
import io.ontoaxis.dataconnection.vo.FeishuLoginVO;
import io.ontoaxis.dataconnection.vo.ResourceConnectionVO;
import io.ontoaxis.dataconnection.vo.StartFeishuLoginVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/**
 * 为一个浏览器会话保留一份有时限的飞书登录草稿。换码前原子消费状态，网络请求期间不持有会话锁。
 * 新的登录取代旧草稿，来源与授权目标由服务端记录，保存时只接受当前身份和地址相符的完成态。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class FeishuLoginSession {

	private static final String KEY = FeishuLoginSession.class.getName();

	private static final SafeLogger LOG = SafeLogger.getLogger(FeishuLoginSession.class);

	private final SecureRandom random = new SecureRandom();

	private final FeishuClient feishuClient;

	private final SourceCredentials sourceCredentials;

	/**
	 * @param feishuClient 授权码交换
	 * @param sourceCredentials 保护会话内的令牌
	 */
	public FeishuLoginSession(FeishuClient feishuClient, SourceCredentials sourceCredentials) {
		this.feishuClient = feishuClient;
		this.sourceCredentials = sourceCredentials;
	}

	/**
	 * 会话中的授权尝试，令牌始终以密文存储。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private static final class Attempt implements java.io.Serializable {

		private final String loginId = UUID.randomUUID().toString();

		private final String issuer;

		private final String subject;

		private final String sourceId;

		private final long version;

		private final String target;

		private final Instant deadline = Instant.now().plusSeconds(600);

		private String state;

		private String verifier;

		private String encrypted;

		private boolean failed;

		private boolean saving;

		/**
		 * @param actor 发起人
		 * @param sourceId 修改目标，新建时为空
		 * @param input 文档与版本
		 * @param state 回调随机状态
		 * @param verifier 校验串
		 */
		Attempt(AuthenticatedIdentity actor, String sourceId, StartFeishuLoginVO input, String state, String verifier) {
			issuer = actor.issuer();
			subject = actor.subject();
			this.sourceId = sourceId;
			version = input.version();
			target = input.target().strip();
			this.state = state;
			this.verifier = verifier;
		}

	}

	/**
	 * @return 不含填充字符的 256 位随机串
	 */
	private String nonce() {
		byte[] data = new byte[32];
		random.nextBytes(data);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
	}

	/**
	 * @param actor 发起人
	 * @param session 当前登录会话
	 * @param sourceId 修改目标，新建时为空
	 * @param input 待授权地址和版本
	 * @return 仅供跳转的入口和草稿标识
	 */
	public FeishuLoginVO start(AuthenticatedIdentity actor, HttpSession session, String sourceId,
			StartFeishuLoginVO input) {
		var attempt = new Attempt(actor, sourceId, input, nonce(), nonce());
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
				.digest(attempt.verifier.getBytes(StandardCharsets.US_ASCII));
			String url = feishuClient.authorize(attempt.target, attempt.state,
					Base64.getUrlEncoder().withoutPadding().encodeToString(digest));
			synchronized (WebUtils.getSessionMutex(session)) {
				session.setAttribute(KEY, attempt);
			}
			LOG.info("开始飞书文档授权 sourceId={}", sourceId);
			return new FeishuLoginVO(attempt.loginId, url);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("缺少 SHA-256", ex);
		}
	}

	/**
	 * @param actor 当前身份
	 * @param session 发起请求的会话
	 * @return 未超时且仍属于本人的登录草稿
	 */
	private Attempt current(AuthenticatedIdentity actor, HttpSession session) {
		if (!(session.getAttribute(KEY) instanceof Attempt attempt) || !attempt.issuer.equals(actor.issuer())
				|| !attempt.subject.equals(actor.subject()))
			throw invalid();
		if (!Instant.now().isBefore(attempt.deadline)) {
			session.removeAttribute(KEY);
			throw invalid();
		}
		return attempt;
	}

	/**
	 * @param actor 当前身份
	 * @param session 回调会话
	 * @param state 飞书返回的状态
	 * @param code 授权码，拒绝授权时为空
	 * @return 是否成功兑换并加密保存授权
	 */
	public boolean complete(AuthenticatedIdentity actor, HttpSession session, String state, String code) {
		Attempt attempt;
		String verifier;
		synchronized (WebUtils.getSessionMutex(session)) {
			attempt = current(actor, session);
			if (state == null || !state.equals(attempt.state))
				throw invalid();
			verifier = attempt.verifier;
			attempt.state = null;
			attempt.verifier = null;
			session.setAttribute(KEY, attempt);
		}
		String encrypted = null;
		try {
			if (code != null && !code.isBlank() && code.length() <= 2048)
				encrypted = sourceCredentials.sealRemote(attempt.loginId, "online-document", attempt.target,
						feishuClient.exchange(code, verifier));
		}
		finally {
			synchronized (WebUtils.getSessionMutex(session)) {
				if (session.getAttribute(KEY) == attempt) {
					attempt.encrypted = encrypted;
					attempt.failed = encrypted == null;
					session.setAttribute(KEY, attempt);
				}
			}
		}
		LOG.info("飞书文档授权结束 sourceId={} success={}", attempt.sourceId, encrypted != null);
		return encrypted != null;
	}

	/**
	 * @param actor 当前身份
	 * @param session 当前会话
	 * @param loginId 本次草稿标识
	 * @return 登录完成标志，授权失败通过错误码返回
	 */
	public boolean ready(AuthenticatedIdentity actor, HttpSession session, String loginId) {
		synchronized (WebUtils.getSessionMutex(session)) {
			var attempt = current(actor, session);
			if (!attempt.loginId.equals(loginId))
				throw invalid();
			if (attempt.failed)
				throw new BusinessException(424, "FEISHU_LOGIN_FAILED", "飞书授权未完成，请重新登录");
			return attempt.encrypted != null;
		}
	}

	/**
	 * 试连复用短期草稿，保存期间防止重复提交，禁止用户直接提交飞书令牌。
	 * @param actor 当前身份
	 * @param session 发起登录的会话
	 * @param sourceId 编辑目标，新建时为空
	 * @param version 编辑版本
	 * @param resource 来源连接输入
	 * @param consume 本次是否保存来源
	 * @return 已核验的远程凭据，沿用原授权时为空
	 */
	public RemoteAuthDTO credentials(AuthenticatedIdentity actor, HttpSession session, String sourceId, long version,
			ResourceConnectionVO resource, boolean consume) {
		var auth = resource.auth();
		if (auth == null || auth.type() != RemoteAuthType.FEISHU)
			return resource.credentials();
		if (!"online-document".equals(resource.connector()) || auth.secret() != null || auth.principal() != null
				|| auth.headers() != null || auth.scope() != null || auth.tokenUrl() != null)
			throw invalid();
		synchronized (WebUtils.getSessionMutex(session)) {
			var attempt = current(actor, session);
			if (attempt.saving || !attempt.loginId.equals(auth.loginId()) || attempt.encrypted == null
					|| !Objects.equals(sourceId, attempt.sourceId) || version != attempt.version
					|| !attempt.target.equals(resource.target().strip()))
				throw invalid();
			var credential = sourceCredentials.openRemote(new ResourceBindingDTO(attempt.loginId, "online-document",
					attempt.target, RemoteAuthType.FEISHU, attempt.encrypted, null));
			if (consume) {
				attempt.saving = true;
				session.setAttribute(KEY, attempt);
			}
			return credential;
		}
	}

	/**
	 * @return 统一的过期和不匹配提示，避免返回会话状态
	 */
	private BusinessException invalid() {
		return new BusinessException(409, "FEISHU_LOGIN_EXPIRED", "飞书登录已过期或绑定信息发生变化，请重新登录");
	}

	/**
	 * 完成后清理同一授权，失败时允许在剩余有效期内重试。
	 * @param session 当前会话
	 * @param loginId 已经占用的授权标识
	 * @param saved 是否已提交
	 */
	public void finishSave(HttpSession session, String loginId, boolean saved) {
		synchronized (WebUtils.getSessionMutex(session)) {
			if (session.getAttribute(KEY) instanceof Attempt attempt && attempt.loginId.equals(loginId)) {
				if (saved)
					session.removeAttribute(KEY);
				else {
					attempt.saving = false;
					session.setAttribute(KEY, attempt);
				}
			}
		}
	}

}
