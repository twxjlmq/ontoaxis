package io.ontoaxis.system.model;

/**
 * 映射 ont_identity 的外部身份引用及显示信息，不保存凭据。
 *
 * @param issuer 可信身份签发者
 * @param subject 签发者内稳定的主体标识
 * @param username 最近登录时登记的登录用户名
 * @param displayName 最近登录时登记的姓名或昵称，缺失时为空字符串
 * @author 乌草坡
 * @since 0.1.0
 */
public record IdentityModel(String issuer, String subject, String username, String displayName) {
}
