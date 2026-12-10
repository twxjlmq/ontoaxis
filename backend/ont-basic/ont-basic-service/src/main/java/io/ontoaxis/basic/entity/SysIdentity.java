package io.ontoaxis.basic.entity;

import io.ontoaxis.core.entity.AbstractRecordCreatorEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 映射 sys_identity 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
@Table(name = "sys_identity", comment = "系统身份信息表")
public class SysIdentity extends AbstractRecordCreatorEntity {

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
