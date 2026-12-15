package io.ontoaxis.basic.vo;

import jakarta.validation.constraints.NotNull;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 本人站内消息接收偏好，保存时完整替换。
 *
 * @param roles 接收角色变动提醒
 * @param tokens 接收个人令牌变动提醒
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "站内消息接收偏好")
public record NotificationPreferencesVO(
		@NotNull @Schema(description = "接收角色变动提醒", requiredMode = Schema.RequiredMode.REQUIRED) Boolean roles,
		@NotNull @Schema(description = "接收个人令牌变动提醒", requiredMode = Schema.RequiredMode.REQUIRED) Boolean tokens) {
}
