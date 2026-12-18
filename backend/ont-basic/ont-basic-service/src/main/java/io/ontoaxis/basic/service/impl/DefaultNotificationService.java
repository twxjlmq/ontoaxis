package io.ontoaxis.basic.service.impl;

import java.time.OffsetDateTime;
import java.util.Optional;

import io.ontoaxis.basic.dto.NotificationDTO;
import io.ontoaxis.basic.dto.NotificationPreferencesDTO;
import io.ontoaxis.basic.repository.NotificationRepository;
import io.ontoaxis.basic.repository.impl.IdentityAccessStore;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.basic.service.NotificationService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 以登录身份的签发者和主体共同限定站内消息及偏好。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultNotificationService implements NotificationService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultNotificationService.class);

	private final Optional<NotificationRepository> notificationRepository;

	private final IdentityAccessStore identityAccessStore;

	private final IdentityDirectoryService identityDirectoryService;

	/**
	 * @param notificationRepository 消息存储，无数据库时缺省
	 * @param identityAccessStore 身份偏好存储
	 * @param identityDirectoryService 可信身份同步服务
	 */
	public DefaultNotificationService(Optional<NotificationRepository> notificationRepository,
			IdentityAccessStore identityAccessStore, IdentityDirectoryService identityDirectoryService) {
		this.notificationRepository = notificationRepository;
		this.identityAccessStore = identityAccessStore;
		this.identityDirectoryService = identityDirectoryService;
	}

	@Override
	@Transactional(readOnly = true)
	public AccessPage<NotificationDTO> findNotifications(AuthenticatedIdentity identity, boolean unreadOnly, int page,
			int pageSize) {
		PageRequest.validateSearch("", page, pageSize);
		Page<NotificationDTO> result = requireRepository().findNotifications(identity.issuer(), identity.subject(),
				unreadOnly, org.springframework.data.domain.PageRequest.of(page - 1, pageSize));
		return new AccessPage<>(result.getContent(), result.getTotalElements());
	}

	@Override
	@Transactional(readOnly = true)
	public long countUnread(AuthenticatedIdentity identity) {
		return requireRepository().countUnread(identity.issuer(), identity.subject());
	}

	@Override
	@Transactional
	public NotificationDTO readNotification(AuthenticatedIdentity identity, String id) {
		String messageId = UuidIdentifier.normalize(id);
		NotificationRepository repository = requireRepository();
		repository.updateReadTime(identity.issuer(), identity.subject(), messageId, OffsetDateTime.now());
		return repository.findNotification(identity.issuer(), identity.subject(), messageId)
			.orElseThrow(() -> new BusinessException(404, "NOTIFICATION_NOT_FOUND", "消息不存在或已不可见"));
	}

	@Override
	@Transactional
	public void readAll(AuthenticatedIdentity identity) {
		requireRepository().updateReadTime(identity.issuer(), identity.subject(), null, OffsetDateTime.now());
	}

	@Override
	@Transactional(readOnly = true)
	public NotificationPreferencesDTO preferences(AuthenticatedIdentity identity) {
		return this.identityAccessStore.findIdentity(identity.issuer(), identity.subject())
			.map(value -> new NotificationPreferencesDTO(value.isRoleNotifications(), value.isTokenNotifications(),
					value.isAutomationNotifications()))
			.orElseGet(() -> new NotificationPreferencesDTO(true, true, true));
	}

	@Override
	@Transactional
	public void updatePreferences(AuthenticatedIdentity identity, NotificationPreferencesDTO preferences) {
		this.identityDirectoryService.syncVerifiedIdentity(identity);
		this.identityAccessStore.updateNotificationPreferences(identity, preferences.roles(), preferences.tokens(),
				preferences.automation());
	}

	@Override
	@Transactional
	public boolean notifyAutomationOwner(AuthenticatedIdentity owner, String runId, String content) {
		String id = UuidIdentifier.normalize(runId);
		if (content == null || content.isBlank() || content.length() > 300 || content.indexOf(0) >= 0)
			throw new BusinessException(422, "INVALID_AUTOMATION_NOTICE", "请填写不超过 300 字的通知正文");
		NotificationRepository repository = requireRepository();
		repository.insertAutomationNotice(owner.issuer(), owner.subject(), id, content);
		String status = repository.getAutomationDeliveryStatus(owner.issuer(), owner.subject(), id);
		LOG.debug("自动化通知投递 runId={} status={}", id, status);
		if ("MUTED".equals(status))
			return false;
		if (!"DELIVERED".equals(status))
			throw new BusinessException(503, "AUTOMATION_NOTICE_UNAVAILABLE", "暂时无法确认通知投递结果");
		return true;
	}

	/**
	 * @return 已配置的消息存储，无业务数据库时拒绝访问
	 */
	private NotificationRepository requireRepository() {
		return this.notificationRepository
			.orElseThrow(() -> new BusinessException(503, "DATABASE_REQUIRED", "站内消息存储暂不可用"));
	}

}
