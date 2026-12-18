package io.ontoaxis.basic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.entity.AbstractRecordEntity;

/**
 * 映射 sys_identity 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
@Table(name = "sys_identity", comment = "系统身份信息表")
public class SysIdentity extends AbstractRecordEntity implements Auditable {

	/** 经过验证的可信身份签发者。 */
	@Column(name = "issuer", length = 512, nullable = false, comment = "经过验证的可信身份签发者")
	private String issuer;

	/** 身份源内稳定主体标识，与签发者组合唯一。 */
	@Column(name = "subject", length = 255, nullable = false, comment = "身份源内稳定主体标识，与签发者组合唯一")
	private String subject;

	/** 最近验证的登录用户名，缺失时为空字符串。 */
	@Column(name = "username", length = 255, nullable = false, comment = "最近验证的登录用户名，缺失时为空字符串")
	private String username;

	/** 最近验证的姓名或昵称，仅供显示及检索，缺失时为空字符串。 */
	@Column(name = "display_name", length = 255, nullable = false, comment = "最近验证的姓名或昵称，仅供显示及检索，缺失时为空字符串")
	private String displayName;

	@Column(name = "suspended", nullable = false, comment = "本地访问是否已暂停")
	private boolean suspended;

	@Column(name = "access_version", nullable = false, comment = "本地访问状态版本")
	private long accessVersion;

	@Column(name = "time_zone", length = 64, comment = "个人时区，空值跟随设备")
	private String timeZone;

	@Column(name = "role_notifications", nullable = false, comment = "接收角色变动提醒")
	private boolean roleNotifications = true;

	@Column(name = "token_notifications", nullable = false, comment = "接收个人令牌变动提醒")
	private boolean tokenNotifications = true;

	@Column(name = "automation_notifications", nullable = false, comment = "接收自动化通知")
	private boolean automationNotifications = true;

	/**
	 * @return 是否接收本人的自动化通知
	 */
	public boolean isAutomationNotifications() {
		return this.automationNotifications;
	}

	/**
	 * @return 是否接收角色变动提醒
	 */
	public boolean isRoleNotifications() {
		return this.roleNotifications;
	}

	/**
	 * @return 是否接收个人令牌变动提醒
	 */
	public boolean isTokenNotifications() {
		return this.tokenNotifications;
	}

	/**
	 * @return 是否已暂停本枢访问
	 */
	public boolean isSuspended() {
		return this.suspended;
	}

	/**
	 * @return 当前本地访问状态版本
	 */
	public long getAccessVersion() {
		return this.accessVersion;
	}

	/**
	 * @return 用户设置的时区，未指定时为空
	 */
	public String getTimeZone() {
		return this.timeZone;
	}

	/**
	 * @return 经过验证的可信身份签发者
	 */
	public String getIssuer() {
		return this.issuer;
	}

	/**
	 * @param issuer 经过验证的可信身份签发者
	 */
	public void setIssuer(String issuer) {
		this.issuer = issuer;
	}

	/**
	 * @return 身份源内稳定主体标识，与签发者组合唯一
	 */
	public String getSubject() {
		return this.subject;
	}

	/**
	 * @param subject 身份源内稳定主体标识，与签发者组合唯一
	 */
	public void setSubject(String subject) {
		this.subject = subject;
	}

	/**
	 * @return 最近验证的登录用户名，缺失时为空字符串
	 */
	public String getUsername() {
		return this.username;
	}

	/**
	 * @param username 最近验证的登录用户名，缺失时为空字符串
	 */
	public void setUsername(String username) {
		this.username = username;
	}

	/**
	 * @return 最近验证的姓名或昵称，仅供显示及检索，缺失时为空字符串
	 */
	public String getDisplayName() {
		return this.displayName;
	}

	/**
	 * @param displayName 最近验证的姓名或昵称，仅供显示及检索，缺失时为空字符串
	 */
	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

}
