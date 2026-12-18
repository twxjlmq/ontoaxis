package io.ontoaxis.basic.repository;

import java.time.OffsetDateTime;
import java.util.Optional;

import io.ontoaxis.basic.dto.NotificationDTO;
import io.ontoaxis.basic.entity.SysNotification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * 站内消息的投递与收件箱，所有读取、计数和已读操作复用同一可见性条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface NotificationRepository extends Repository<SysNotification, String> {

	String VISIBLE = """
			n.issuer = :issuer and n.subject = :subject and n.deliveryStatus = 'DELIVERED'
			and (n.kind <> ROLE_ASSIGNED or exists (
			  select 1 from SysSubjectRole m join SysRole r on r.id = m.roleId
			  where m.issuer = n.issuer and m.subject = n.subject and m.roleId = n.sourceId
			    and m.grantedAt = n.grantedAt and r.enabled = true
			))
			""";

	String FILTER = VISIBLE + " and (:unreadOnly = false or n.readAt is null)";

	/**
	 * 在一次写入内判断接收偏好并去重。仅允许先前失败的投递被重新处理。
	 * @param issuer 接收人签发者
	 * @param subject 接收主体
	 * @param kind 来源事件编码
	 * @param sourceId 来源标识
	 * @param grantedAt 角色授权时间，令牌事件为空
	 * @param attempts 尝试次数
	 * @param failed 是否记录最终失败
	 */
	@Modifying
	@Query(value = """
			insert into sys_notification (issuer,subject,kind,source_id,granted_at,attempts,delivery_status)
			select :issuer,:subject,:kind,:sourceId,:grantedAt,:attempts,
			case when :failed then 'FAILED'
			     when coalesce((select case when cast(:grantedAt as timestamptz) is null then token_notifications else role_notifications end
			                     from sys_identity where issuer=:issuer and subject=:subject), true) then 'DELIVERED'
			     else 'MUTED' end
			on conflict (issuer,subject,kind,source_id,granted_at) do update
			set delivery_status = excluded.delivery_status, attempts = sys_notification.attempts + excluded.attempts,
			    sent_at = excluded.sent_at
			where sys_notification.delivery_status = 'FAILED'
			""",
			nativeQuery = true)
	void insertDelivery(String issuer, String subject, String kind, String sourceId, OffsetDateTime grantedAt,
			int attempts, boolean failed);

	/**
	 * @param issuer 签发者
	 * @param subject 本人主体
	 * @param unreadOnly 是否只查未读
	 * @param pageable 分页边界
	 * @return 按投递时间和主键倒序的消息摘要
	 */
	@Query(value = "select new io.ontoaxis.basic.dto.NotificationDTO(n.id,n.kind,n.sentAt,n.readAt,null,null) "
			+ "from SysNotification n where " + FILTER + " order by n.sentAt desc,n.id desc",
			countQuery = "select count(n) from SysNotification n where " + FILTER)
	Page<NotificationDTO> findNotifications(String issuer, String subject, boolean unreadOnly, Pageable pageable);

	/**
	 * @param issuer 签发者
	 * @param subject 本人主体
	 * @return 当前可见的未读消息数量
	 */
	@Query("select count(n) from SysNotification n where " + VISIBLE + " and n.readAt is null")
	long countUnread(String issuer, String subject);

	/**
	 * 打开时按同一数据库快照校验角色关联并提取当前名称。
	 * @param issuer 签发者
	 * @param subject 本人主体
	 * @param id 消息标识
	 * @return 不可见或不存在时为空
	 */
	@Query("select new io.ontoaxis.basic.dto.NotificationDTO(n.id,n.kind,n.sentAt,n.readAt,role.name,n.automationText) "
			+ "from SysNotification n left join SysRole role on n.kind=ROLE_ASSIGNED and role.id=n.sourceId where "
			+ VISIBLE + " and n.id=:id")
	Optional<NotificationDTO> findNotification(String issuer, String subject, String id);

	/**
	 * 仅记录首次阅读时间。
	 * @param issuer 签发者
	 * @param subject 本人主体
	 * @param id 消息标识，仅内部全部已读操作传空
	 * @param now 阅读时间
	 */
	@Modifying
	@Query("update SysNotification n set n.readAt=:now where " + VISIBLE
			+ " and n.readAt is null and (:id is null or n.id=:id)")
	void updateReadTime(String issuer, String subject, String id, OffsetDateTime now);

	/**
	 * 按自动化运行去重，重试时不因接收偏好变化改写此前结论。
	 * @param issuer 身份签发者
	 * @param subject 规则负责人
	 * @param runId 运行标识
	 * @param content 规则负责人填写的纯文本
	 */
	@Modifying
	@Query(value = """
			insert into sys_notification (issuer,subject,kind,source_id,automation_text,attempts,delivery_status)
			select :issuer,:subject,'AUTOMATION',:runId,:content,1,
			       case when coalesce((select automation_notifications from sys_identity
			                where issuer=:issuer and subject=:subject),true) then 'DELIVERED' else 'MUTED' end
			on conflict (issuer,subject,kind,source_id,granted_at) do nothing
			""", nativeQuery = true)
	void insertAutomationNotice(String issuer, String subject, String runId, String content);

	/**
	 * @param issuer 身份签发者
	 * @param subject 规则负责人
	 * @param runId 自动化运行标识
	 * @return 此次运行的首次投递结果
	 */
	@Query("""
			select n.deliveryStatus from SysNotification n
			where n.issuer=:issuer and n.subject=:subject and n.kind=AUTOMATION and n.sourceId=:runId
			""")
	String getAutomationDeliveryStatus(String issuer, String subject, String runId);

}
