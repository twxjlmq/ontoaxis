package io.ontoaxis.basic.service.impl;

import java.time.OffsetDateTime;
import java.util.Optional;

import io.ontoaxis.basic.event.NotificationKind;
import io.ontoaxis.basic.repository.NotificationRepository;
import io.ontoaxis.core.repository.UuidIdentifier;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在来源事务提交后单独写入站内消息，每次重试使用独立事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class NotificationDeliveryService {

	private final Optional<NotificationRepository> notificationRepository;

	/**
	 * @param notificationRepository 站内消息存储，无数据库模式下缺省
	 */
	public NotificationDeliveryService(Optional<NotificationRepository> notificationRepository) {
		this.notificationRepository = notificationRepository;
	}

	/**
	 * 保存从可信变更事件提取的接收主体和去重依据。
	 * @param issuer 身份来源
	 * @param subject 接收主体
	 * @param kind 白名单事件类型
	 * @param sourceId 来源记录标识
	 * @param grantedAt 角色授权时间
	 * @param attempts 投递尝试次数
	 * @param failed 是否记录失败状态
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void recordDelivery(String issuer, String subject, NotificationKind kind, String sourceId,
			OffsetDateTime grantedAt, int attempts, boolean failed) {
		this.notificationRepository.orElseThrow()
			.insertDelivery(issuer, subject, kind.name(), UuidIdentifier.normalize(sourceId), grantedAt, attempts,
					failed);
	}

}
