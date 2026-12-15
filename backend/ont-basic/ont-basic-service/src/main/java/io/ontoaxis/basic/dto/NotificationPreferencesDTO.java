package io.ontoaxis.basic.dto;

/**
 * 本人的站内消息接收偏好。
 *
 * @param roles 接收角色变动
 * @param tokens 接收个人令牌变动
 * @author 乌草坡
 * @since 0.1.0
 */
public record NotificationPreferencesDTO(boolean roles, boolean tokens) {
}
