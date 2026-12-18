package io.ontoaxis.basic.service;

import io.ontoaxis.basic.dto.NotificationDTO;
import io.ontoaxis.basic.dto.NotificationPreferencesDTO;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 本人站内消息与接收偏好。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface NotificationService {

	/**
	 * 根据本人的通知偏好投递一次，重复提交返回首次结果。
	 * @param owner 已验证的自动化负责人
	 * @param runId 自动化运行标识
	 * @param content 负责人直接配置的纯文本，不得插值事件参数
	 * @return 已投递返回 true，偏好静默返回 false
	 */
	boolean notifyAutomationOwner(AuthenticatedIdentity owner, String runId, String content);

	/**
	 * @param identity 当前身份
	 * @param unreadOnly 仅查询未读消息
	 * @param page 页码
	 * @param pageSize 每页条数
	 * @return 可见消息摘要
	 */
	AccessPage<NotificationDTO> findNotifications(AuthenticatedIdentity identity, boolean unreadOnly, int page,
			int pageSize);

	/**
	 * @param identity 当前身份
	 * @return 本人可见未读消息数量
	 */
	long countUnread(AuthenticatedIdentity identity);

	/**
	 * @param identity 当前身份
	 * @param id 消息标识
	 * @return 已标记为已读的消息详情，不可见时按不存在处理
	 */
	NotificationDTO readNotification(AuthenticatedIdentity identity, String id);

	/**
	 * 仅标记当前可见消息，不执行业务操作。
	 * @param identity 当前身份
	 */
	void readAll(AuthenticatedIdentity identity);

	/**
	 * @param identity 当前身份
	 * @return 当前偏好，未配置时默认接收
	 */
	NotificationPreferencesDTO preferences(AuthenticatedIdentity identity);

	/**
	 * @param identity 当前身份
	 * @param preferences 对后续消息生效的接收偏好
	 */
	void updatePreferences(AuthenticatedIdentity identity, NotificationPreferencesDTO preferences);

}
