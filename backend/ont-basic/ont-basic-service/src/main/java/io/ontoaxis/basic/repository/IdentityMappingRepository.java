package io.ontoaxis.basic.repository;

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
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			insert into sys_identity(issuer, subject, username, display_name)
			values (:issuer, :subject, :username, :displayName)
			on conflict (issuer, subject) do update
			set username = excluded.username, display_name = excluded.display_name
			""", nativeQuery = true)
	void upsertIdentity(@Param("issuer") String issuer, @Param("subject") String subject,
			@Param("username") String username, @Param("displayName") String displayName);

	/**
	 * 按已验证的稳定标识读取本地状态。
	 * @param issuer 可信签发者
	 * @param subject 稳定标识
	 * @return 本地身份记录
	 */
	Optional<SysIdentity> findByIssuerAndSubject(String issuer, String subject);

	/**
	 * 在版本一致时切换本地访问状态。
	 * @param issuer 可信签发者
	 * @param subject 稳定标识
	 * @param suspended 是否暂停
	 * @param version 状态版本
	 * @return 更新条数
	 */
	@Modifying(clearAutomatically = true)
	@Query("update SysIdentity i set i.suspended=:suspended,i.accessVersion=i.accessVersion+1 where i.issuer=:issuer and i.subject=:subject and i.accessVersion=:version and i.suspended<>:suspended")
	int updateAccess(String issuer, String subject, boolean suspended, long version);

	/**
	 * 仅更新当前主体的偏好。
	 * @param issuer 可信签发者
	 * @param subject 稳定标识
	 * @param timeZone 时区，空值跟随设备
	 */
	@Modifying(clearAutomatically = true)
	@Query("update SysIdentity i set i.timeZone=:timeZone where i.issuer=:issuer and i.subject=:subject")
	void updateTimeZone(String issuer, String subject, String timeZone);

	/**
	 * 仅修改指定身份的站内消息偏好。
	 * @param issuer 身份签发者
	 * @param subject 稳定主体
	 * @param roles 接收角色变动
	 * @param tokens 接收个人令牌变动
	 */
	@Modifying(clearAutomatically = true)
	@Query("update SysIdentity i set i.roleNotifications=:roles,i.tokenNotifications=:tokens where i.issuer=:issuer and i.subject=:subject")
	void updateNotificationPreferences(String issuer, String subject, boolean roles, boolean tokens);

}
