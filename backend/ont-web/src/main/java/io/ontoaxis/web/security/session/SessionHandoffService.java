package io.ontoaxis.web.security.session;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import io.ontoaxis.core.IdentityAdmissionService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.web.dto.SessionHandoffDTO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

/**
 * 签发并核验新标签页使用的一次性会话交接令牌。
 *
 * <p>
 * 令牌仅在当前进程内存中保存摘要，短时有效且只能消费一次；签发要求当前浏览器会话已认证并准入，
 * 核验时再次检查认证新鲜度和本地准入，返回原会话的可信认证用于新标签页建立或确认会话。
 * 不记录令牌原文、会话标识或完整地址。服务重启或多实例路由到其他进程时令牌失效，按重新登录处理。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class SessionHandoffService {

	private static final SafeLogger logger = SafeLogger.getLogger(SessionHandoffService.class);

	private static final Duration LIFETIME = Duration.ofSeconds(60);

	private static final int MAX_PENDING = 512;

	private static final int TOKEN_BYTES = 32;

	private static final int MAX_TOKEN_LENGTH = 256;

	private final IdentityAdmissionService identityAdmissionService;

	private final long maxAuthenticationAgeSeconds;

	private final SecureRandom secureRandom = new SecureRandom();

	private final ConcurrentHashMap<String, PendingHandoff> pendingHandoffs = new ConcurrentHashMap<>();

	/**
	 * 创建会话交接服务。
	 * @param identityAdmissionService 当前身份准入规则
	 * @param maxAuthenticationAgeSeconds 距最近 OIDC 认证允许的最大秒数
	 */
	public SessionHandoffService(IdentityAdmissionService identityAdmissionService,
			@Value("${ontoaxis.identity.max-authentication-age-seconds:1800}") long maxAuthenticationAgeSeconds) {
		if (maxAuthenticationAgeSeconds <= 0) {
			throw new IllegalArgumentException("认证最大时长必须大于零");
		}
		this.identityAdmissionService = identityAdmissionService;
		this.maxAuthenticationAgeSeconds = maxAuthenticationAgeSeconds;
	}

	/**
	 * 为当前已认证会话签发一次性交接令牌。
	 * @param authentication 当前可信认证
	 * @return 令牌原文及有效期
	 */
	public SessionHandoffDTO issue(Authentication authentication) {
		Instant now = Instant.now();
		requireAdmittedUser(authentication, now);
		purgeExpired(now);
		if (this.pendingHandoffs.size() >= MAX_PENDING) {
			evictEarliest();
		}
		byte[] bytes = new byte[TOKEN_BYTES];
		this.secureRandom.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		this.pendingHandoffs.put(digest(token), new PendingHandoff(authentication, now.plus(LIFETIME)));
		logger.debug("新标签页会话交接令牌已签发 pendingCount={}", this.pendingHandoffs.size());
		return new SessionHandoffDTO(token, LIFETIME.toSeconds());
	}

	/**
	 * 核验并消费一次性交接令牌；无效、过期或已使用时返回空。
	 * @param token 页面地址中携带的令牌
	 * @return 通过准入检查的原会话认证
	 */
	public Optional<Authentication> consume(String token) {
		if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
			logger.debug("新标签页会话交接令牌核验 result=invalid_format");
			return Optional.empty();
		}
		PendingHandoff handoff = this.pendingHandoffs.remove(digest(token));
		Instant now = Instant.now();
		purgeExpired(now);
		if (handoff == null) {
			logger.debug("新标签页会话交接令牌核验 result=invalid");
			return Optional.empty();
		}
		if (!handoff.expiresAt().isAfter(now)) {
			logger.debug("新标签页会话交接令牌核验 result=expired");
			return Optional.empty();
		}
		requireAdmittedUser(handoff.authentication(), now);
		logger.debug("新标签页会话交接令牌核验 result=matched");
		return Optional.of(handoff.authentication());
	}

	/**
	 * 确认认证主体仍是有效且已准入的 OIDC 身份。
	 * @param authentication 待核验认证
	 * @param now 当前时间
	 * @return 有效的 OIDC 用户
	 */
	private OidcUser requireAdmittedUser(Authentication authentication, Instant now) {
		if (authentication == null || !(authentication.getPrincipal() instanceof OidcUser user)) {
			logger.warn("新标签页会话交接身份无效 result=invalid_principal");
			throw new BusinessException(401, "UNAUTHENTICATED", "请先登录或重新登录。");
		}
		if (user.getIssuedAt() == null
				|| !user.getIssuedAt().plusSeconds(this.maxAuthenticationAgeSeconds).isAfter(now)) {
			logger.warn("新标签页会话交接认证已过期 result=authentication_expired");
			throw new BusinessException(401, "AUTHENTICATION_EXPIRED", "当前登录状态已过期，请重新登录。");
		}
		if (!this.identityAdmissionService.isAdmitted(user.getIssuer().toString(), user.getSubject())) {
			logger.warn("新标签页会话交接身份准入被拒绝 result=not_admitted");
			throw new BusinessException(403, "IDENTITY_NOT_ADMITTED", "当前账户暂时无法访问 OntoAxis，请联系管理员。");
		}
		return user;
	}

	/**
	 * 清理已过期的待核验令牌。
	 * @param now 当前时间
	 */
	private void purgeExpired(Instant now) {
		this.pendingHandoffs.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
	}

	/**
	 * 达到上限时淘汰最早到期的待核验令牌，避免无界增长。
	 */
	private void evictEarliest() {
		this.pendingHandoffs.entrySet()
			.stream()
			.min(Comparator.comparing(entry -> entry.getValue().expiresAt()))
			.ifPresent(entry -> this.pendingHandoffs.remove(entry.getKey(), entry.getValue()));
		logger.debug("新标签页会话交接令牌达到上限 pendingCount={}", this.pendingHandoffs.size());
	}

	/**
	 * 计算令牌摘要作为内存索引键。
	 * @param token 令牌原文
	 * @return 十六进制 SHA-256 摘要
	 */
	private String digest(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("当前运行环境缺少SHA-256", exception);
		}
	}

	/**
	 * 待核验的一次性交接记录。
	 *
	 * @param authentication 原会话可信认证
	 * @param expiresAt 过期时间
	 */
	private record PendingHandoff(Authentication authentication, Instant expiresAt) {

	}

}
