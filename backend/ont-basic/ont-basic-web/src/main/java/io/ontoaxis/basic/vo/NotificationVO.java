package io.ontoaxis.basic.vo;

import java.time.OffsetDateTime;

import io.ontoaxis.basic.dto.NotificationDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 个人站内消息，不对外暴露来源记录标识和接收人。
 *
 * @param id 消息标识
 * @param title 通用标题
 * @param sentAt 投递时间
 * @param read 是否已读
 * @param content 打开后才提供的正文
 * @param personalToken 是否可前往本人令牌页
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "本人可见的站内消息")
public record NotificationVO(@Schema(description = "消息标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "消息标题", requiredMode = Schema.RequiredMode.REQUIRED) String title,
		@Schema(description = "投递时间", requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime sentAt,
		@Schema(description = "是否已读", requiredMode = Schema.RequiredMode.REQUIRED) boolean read,
		@Schema(description = "消息正文，仅打开时返回", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) String content,
		@Schema(description = "是否为本人的个人令牌消息", requiredMode = Schema.RequiredMode.REQUIRED) boolean personalToken) {
	/**
	 * @param message 当前身份的可见消息
	 * @param detail 是否加载正文
	 * @return 消息摘要或详情
	 */
	public static NotificationVO fromDTO(NotificationDTO message, boolean detail) {
		boolean token = switch (message.kind()) {
			case TOKEN_CREATED, TOKEN_ROTATED, TOKEN_REVOKED -> true;
			case ROLE_ASSIGNED, ROLE_REVOKED, AUTOMATION -> false;
		};
		return new NotificationVO(message.id(), message.kind().title(), message.sentAt(), message.readAt() != null,
				detail ? content(message) : null, token);
	}

	/**
	 * @param message 按当前身份读取的消息
	 * @return 本人配置的提示或系统消息正文
	 */
	private static String content(NotificationDTO message) {
		return switch (message.kind()) {
			case AUTOMATION -> message.automationText();
			default -> message.kind().content(message.roleName());
		};
	}
}
