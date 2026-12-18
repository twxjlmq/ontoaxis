package io.ontoaxis.basic.repository;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.basic.entity.SysIdentity;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 只写入经身份平台验证的显示缓存，实时目录检索由身份平台负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityMappingRepository extends Repository<SysIdentity, String> {

	/**
	 * 同一身份可能并发登录，按唯一键原子插入或更新显示信息。
	 * @param issuer 可信签发者
	 * @param subject 签发者内稳定主体标识
	 * @param username 最近登录用户名，缺失时为空字符串
	 * @param displayName 姓名或昵称，缺失时清空旧值
	 * @param actorId 通过登录验证的操作人标识
	 * @param actorName 登录时的操作人姓名
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			insert into sys_identity(issuer, subject, username, display_name, creator_id, creator)
			values (:issuer, :subject, :username, :displayName, :actorId, :actorName)
			on conflict (issuer, subject) do update
			set username = excluded.username, display_name = excluded.display_name,
			    updater_id = excluded.creator_id, updater = excluded.creator, update_time = localtimestamp
			where (sys_identity.username, sys_identity.display_name) is distinct from (excluded.username, excluded.display_name)
			""",
			nativeQuery = true)
	void upsertIdentity(@Param("issuer") String issuer, @Param("subject") String subject,
			@Param("username") String username, @Param("displayName") String displayName,
			@Param("actorId") String actorId, @Param("actorName") String actorName);

	/**
	 * 按已验证的稳定标识读取本地状态。
	 * @param issuer 可信签发者
	 * @param subject 稳定标识
	 * @return 本地身份记录
	 */
	Optional<SysIdentity> findByIssuerAndSubject(String issuer, String subject);

	/**
	 * 按当前目录页的主体批量读取本地映射。
	 * @param issuer 身份签发者
	 * @param subjects 当前页主体标识
	 * @return 已存在的本地身份
	 */
	List<SysIdentity> findByIssuerAndSubjectIn(String issuer, List<String> subjects);

	/**
	 * 在版本一致时切换本地访问状态。
	 * @param issuer 可信签发者
	 * @param subject 稳定标识
	 * @param suspended 是否暂停
	 * @param version 状态版本
	 * @param actorId 可信操作人标识
	 * @param actorName 可信操作人姓名
	 * @return 更新条数
	 */
	@Modifying(clearAutomatically = true)
	@Query("""
			update SysIdentity i
			set i.updateTime=local datetime,i.updaterId=:actorId,i.updater=:actorName,
			    i.suspended=:suspended,i.accessVersion=i.accessVersion+1
			where i.issuer=:issuer and i.subject=:subject and i.accessVersion=:version and i.suspended<>:suspended
			""")
	int updateAccess(String issuer, String subject, boolean suspended, long version, String actorId, String actorName);

	/**
	 * 仅更新当前主体的偏好。
	 * @param issuer 可信签发者
	 * @param subject 稳定标识
	 * @param timeZone 时区，空值跟随设备
	 * @param actorId 可信操作人标识
	 * @param actorName 可信操作人姓名
	 */
	@Modifying(clearAutomatically = true)
	@Query("""
			update SysIdentity i
			set i.updateTime=local datetime,i.updaterId=:actorId,i.updater=:actorName,
			    i.timeZone=:timeZone
			where i.issuer=:issuer and i.subject=:subject and i.timeZone is distinct from :timeZone
			""")
	void updateTimeZone(String issuer, String subject, String timeZone, String actorId, String actorName);

	/**
	 * 仅修改指定身份的站内消息偏好。
	 * @param issuer 身份签发者
	 * @param subject 稳定主体
	 * @param roles 接收角色变动
	 * @param tokens 接收个人令牌变动
	 * @param automation 接收自动化通知，为空时保留原值
	 * @param actorId 可信操作人标识
	 * @param actorName 可信操作人姓名
	 */
	@Modifying(clearAutomatically = true)
	@Query("""
			update SysIdentity i
			set i.updateTime=local datetime,i.updaterId=:actorId,i.updater=:actorName,
			    i.roleNotifications=:roles,i.tokenNotifications=:tokens,
			    i.automationNotifications=coalesce(:automation,i.automationNotifications)
			where i.issuer=:issuer and i.subject=:subject
			    and (i.roleNotifications<>:roles or i.tokenNotifications<>:tokens or i.automationNotifications<>:automation)
			""")
	void updateNotificationPreferences(String issuer, String subject, boolean roles, boolean tokens, Boolean automation,
			String actorId, String actorName);

}
