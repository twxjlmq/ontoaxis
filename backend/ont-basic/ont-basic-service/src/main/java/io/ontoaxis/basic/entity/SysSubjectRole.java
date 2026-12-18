package io.ontoaxis.basic.entity;

import java.io.Serializable;
import java.time.OffsetDateTime;

import io.ontoaxis.core.entity.OntoEntity;
import jakarta.persistence.Column;
import io.ontoaxis.core.Auditable;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/**
 * 映射 sys_subject_role 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Table(name = "sys_subject_role", comment = "系统身份角色关联表")
@IdClass(SysSubjectRole.Key.class)
public class SysSubjectRole implements OntoEntity<SysSubjectRole.Key>, Auditable {

	/** 已验证的 OIDC 身份签发者，与 subject 共同确定稳定身份。 */
	@Id
	@Column(name = "issuer", length = 512, nullable = false, comment = "已验证的 OIDC 身份签发者，与 subject 共同确定稳定身份")
	private String issuer;

	/** 身份源内不可变主体标识 sub，不使用可修改的用户名。 */
	@Id
	@Column(name = "subject", length = 255, nullable = false, comment = "身份源内不可变主体标识 sub，不使用可修改的用户名")
	private String subject;

	/** 关联的本枢业务角色UUID格式字符串主键。 */
	@Id
	@Column(name = "role_id", length = 50, nullable = false, comment = "关联的本枢业务角色UUID格式字符串主键")
	private String roleId;

	/** 角色关联建立时间，存储带时区时间点。 */
	@Column(name = "granted_at", nullable = false, comment = "角色关联建立时间，存储带时区时间点")
	private OffsetDateTime grantedAt;

	@Column(name = "creator", length = 255, comment = "授予角色的操作人")
	private String creator;

	@Column(name = "creator_id", length = 50, comment = "授予角色的操作人标识")
	private String creatorId;

	/** JPA实例化入口，业务使用仓储创建并映射不可变快照。 */
	public SysSubjectRole() {
	}

	/**
	 * @return 已验证的 OIDC 身份签发者，与 subject 共同确定稳定身份
	 */
	public String getIssuer() {
		return this.issuer;
	}

	/**
	 * @param issuer 已验证的 OIDC 身份签发者，与 subject 共同确定稳定身份
	 */
	public void setIssuer(String issuer) {
		this.issuer = issuer;
	}

	/**
	 * @return 身份源内不可变主体标识 sub，不使用可修改的用户名
	 */
	public String getSubject() {
		return this.subject;
	}

	/**
	 * @param subject 身份源内不可变主体标识 sub，不使用可修改的用户名
	 */
	public void setSubject(String subject) {
		this.subject = subject;
	}

	/**
	 * @return 关联的本枢业务角色UUID格式字符串主键
	 */
	public String getRoleId() {
		return this.roleId;
	}

	/**
	 * @param roleId 关联的本枢业务角色UUID格式字符串主键
	 */
	public void setRoleId(String roleId) {
		this.roleId = roleId;
	}

	/**
	 * @return 角色关联建立时间，存储带时区时间点
	 */
	public OffsetDateTime getGrantedAt() {
		return this.grantedAt;
	}

	/**
	 * @param grantedAt 角色关联建立时间，存储带时区时间点
	 */
	public void setGrantedAt(OffsetDateTime grantedAt) {
		this.grantedAt = grantedAt;
	}

	/**
	 * 关联表复合主键；仅供JPA定位实体，不作为对外接口参数。
	 *
	 * @param issuer 主键组成部分
	 * @param subject 主键组成部分
	 * @param roleId 主键组成部分
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Key(String issuer, String subject, String roleId) implements Serializable {
	}

	@Override
	public Key getId() {
		return new Key(this.issuer, this.subject, this.roleId);
	}

	@Override
	public void setId(Key id) {
		this.issuer = id.issuer();
		this.subject = id.subject();
		this.roleId = id.roleId();
	}

}
