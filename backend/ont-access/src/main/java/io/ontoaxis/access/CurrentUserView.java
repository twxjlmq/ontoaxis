package io.ontoaxis.access;

/**
 * 提供给浏览器的最小当前用户信息，不包含认证令牌。
 *
 * @param subject 身份源内稳定主体标识
 * @param username 展示用户名，不作为身份主键
 * @param displayName 展示名称
 * @param administrator 当前稳定身份是否具有本枢管理员授权
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public record CurrentUserView(String subject, String username, String displayName, boolean administrator) {
}
