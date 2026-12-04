package io.ontoaxis.platform.security.identity;

/**
 * 提供框架已验证的登录身份，不包含令牌、密码或完整 claims。
 *
 * @param issuer 可信身份签发者
 * @param subject 签发者内稳定主体标识
 * @param username 已验证身份中的 preferred_username，仅用于首次显式匹配，可为空
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public record AuthenticatedIdentity(String issuer, String subject, String username) {
}
