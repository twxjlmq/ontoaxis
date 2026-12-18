package io.ontoaxis.core.security.identity;

import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * 提供框架已验证的登录身份，不包含令牌、密码或完整claims。
 *
 * @param issuer 可信身份签发者
 * @param subject 签发者内稳定主体标识
 * @param username 登录用户名，用于显示及首次显式匹配，可为空
 * @param displayName 姓名或昵称，仅用于展示，可为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record AuthenticatedIdentity(String issuer, String subject, String username, String displayName) {

	/**
	 * @return 可写入记录显示字段的操作人名称，优先使用姓名，其次用户名
	 */
	public String recordName() {
		String name = displayName == null || displayName.isBlank() ? username : displayName;
		if (name == null || name.isBlank())
			return null;
		return name.codePointCount(0, name.length()) > 25 ? name.substring(0, name.offsetByCodePoints(0, 25)) : name;
	}

	/**
	 * 创建仅用于稳定身份引用或用户名匹配的身份，不提供显示名称。
	 * @param issuer 可信身份签发者
	 * @param subject 稳定主体标识
	 * @param username 登录用户名，可为空
	 */
	public AuthenticatedIdentity(String issuer, String subject, String username) {
		this(issuer, subject, username, null);
	}

	/**
	 * 从经过框架验证的OIDC身份提取必要信息，优先姓名，其次昵称。
	 * @param user 经过认证的OIDC用户
	 * @return 最小身份及名称，不复制完整claims
	 */
	public static AuthenticatedIdentity fromOidcUser(OidcUser user) {
		String name = user.getFullName();
		if (name == null || name.isBlank()) {
			name = user.getClaimAsString("nickname");
		}
		return new AuthenticatedIdentity(user.getIssuer().toString(), user.getSubject(), user.getPreferredUsername(),
				name == null ? "" : name.strip());
	}
}
