package io.ontoaxis.basic.entity;

import java.time.OffsetDateTime;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import io.ontoaxis.basic.event.NotificationKind;
import io.ontoaxis.core.entity.AbstractCreateTime;

/**
 * 映射站内消息投递记录，展示内容由事件类型与当前授权动态生成。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "sys_notification", comment = "个人站内消息与投递记录")
public class SysNotification extends AbstractCreateTime {

	@Column(name = "issuer", length = 512, nullable = false, comment = "身份签发者")
	private String issuer;

	@Column(name = "subject", length = 255, nullable = false, comment = "稳定主体标识")
	private String subject;

	@Enumerated(EnumType.STRING)
	@Column(name = "kind", length = 32, nullable = false, comment = "来源事件类型")
	private NotificationKind kind;

	@Column(name = "source_id", length = 50, nullable = false, comment = "来源记录标识")
	private String sourceId;

	@Column(name = "automation_text", length = 300, comment = "本人设置的自动化消息正文")
	private String automationText;

	@Column(name = "granted_at", comment = "角色授权时间")
	private OffsetDateTime grantedAt;

	@Column(name = "delivery_status", length = 16, nullable = false, comment = "投递状态")
	private String deliveryStatus;

	@Column(name = "attempts", nullable = false, comment = "投递尝试次数")
	private int attempts;

	@Column(name = "sent_at", nullable = false, comment = "投递处理时间")
	private OffsetDateTime sentAt;

	@Column(name = "read_at", comment = "首次阅读时间")
	private OffsetDateTime readAt;

}
