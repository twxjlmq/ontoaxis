package io.ontoaxis.basic.service.impl;

import java.time.OffsetDateTime;

import io.ontoaxis.basic.entity.SysSubjectRole;
import io.ontoaxis.basic.event.NotificationKind;
import io.ontoaxis.core.dto.ChangeAuditLogDTO;
import io.ontoaxis.core.event.DataChangeEvent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 只向实际成员或令牌持有人投递站内提醒，忽略无关变更和事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public final class NotificationListener {

	private static final Logger logger = LoggerFactory.getLogger(NotificationListener.class);

	private static final int MAX_ATTEMPTS = 2;

	private final NotificationDeliveryService notificationDeliveryService;

	/**
	 * @param notificationDeliveryService 独立投递事务
	 */
	public NotificationListener(NotificationDeliveryService notificationDeliveryService) {
		this.notificationDeliveryService = notificationDeliveryService;
	}

	/**
	 * @param change 实际写入或删除的角色成员关联
	 */
	@TransactionalEventListener(fallbackExecution = true)
	public void onMembershipChange(DataChangeEvent change) {
		if (!(change.entity() instanceof SysSubjectRole member)
				|| change.changeType() == DataChangeEvent.ChangeType.UPDATE)
			return;
		NotificationKind kind = change.changeType() == DataChangeEvent.ChangeType.CREATE
				? NotificationKind.ROLE_ASSIGNED : NotificationKind.ROLE_REVOKED;
		deliver(member.getIssuer(), member.getSubject(), kind, member.getRoleId(), member.getGrantedAt());
	}

	/**
	 * 个人令牌只能由本人管理，轮换只通知新令牌的签发，不重复提醒旧令牌失效。
	 * @param change 提交后的凭据变更
	 */
	@TransactionalEventListener(fallbackExecution = true)
	public void onTokenChange(ChangeAuditLogDTO change) {
		if (!"PERSONAL_TOKEN".equals(change.resourceType()))
			return;
		NotificationKind kind = switch (change.operation()) {
			case "TOKEN_CREATED" -> NotificationKind.TOKEN_CREATED;
			case "TOKEN_ROTATED" -> NotificationKind.TOKEN_ROTATED;
			case "TOKEN_REVOKED" -> NotificationKind.TOKEN_REVOKED;
			default -> null;
		};
		if (kind != null)
			deliver(change.actor().issuer(), change.actor().subject(), kind, change.resourceId(), null);
	}

	/**
	 * 重试仅写投递记录。存储持续不可用时只记录失败分类，不回放源操作。
	 * @param issuer 签发者
	 * @param subject 接收主体
	 * @param kind 消息类型
	 * @param sourceId 事件来源标识
	 * @param grantedAt 角色授权时间
	 */
	private void deliver(String issuer, String subject, NotificationKind kind, String sourceId,
			OffsetDateTime grantedAt) {
		for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
			try {
				this.notificationDeliveryService.recordDelivery(issuer, subject, kind, sourceId, grantedAt, attempt,
						false);
				return;
			}
			catch (RuntimeException exception) {
				logger.warn("站内消息投递失败，类型={}，次数={}，分类={}", kind, attempt, exception.getClass().getSimpleName());
			}
		}
		try {
			this.notificationDeliveryService.recordDelivery(issuer, subject, kind, sourceId, grantedAt, MAX_ATTEMPTS,
					true);
		}
		catch (RuntimeException exception) {
			logger.error("站内消息投递状态无法保存，状态=FAILED，类型={}，次数={}，分类={}", kind, MAX_ATTEMPTS,
					exception.getClass().getSimpleName());
		}
	}

}
