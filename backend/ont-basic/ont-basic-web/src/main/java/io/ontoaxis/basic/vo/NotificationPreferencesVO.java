package io.ontoaxis.basic.vo;

import jakarta.validation.constraints.NotNull;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 本人站内消息接收偏好。
 *
 * @param roles 接收角色变动提醒
 * @param tokens 接收个人令牌变动提醒
 * @param automation 接收自动化通知，未传时保留原值
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "站内消息接收偏好")
public record NotificationPreferencesVO(
		@NotNull @Schema(description = "接收角色变动提醒", requiredMode = Schema.RequiredMode.REQUIRED) Boolean roles,
		@NotNull @Schema(description = "接收个人令牌变动提醒", requiredMode = Schema.RequiredMode.REQUIRED) Boolean tokens,
		@Schema(description = "接收自动化通知，未传时保留原值", requiredMode = Schema.RequiredMode.NOT_REQUIRED) Boolean automation) {
}
