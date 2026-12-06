package io.ontoaxis.access.service;

/**
 * 提供已验证身份的最小目录投影，不保存凭据。
 *
 * @param issuer 可信身份签发者
 * @param subject 签发者内稳定的主体标识
 * @param username 最近登录时登记的登录用户名
 * @param displayName 最近登录时登记的姓名或昵称，缺失时为空字符串
 * @author 乌草坡
 * @since 0.1.0
 */
public record IdentityView(String issuer, String subject, String username, String displayName) {
}
