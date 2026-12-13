package io.ontoaxis.basic.entity;

import io.ontoaxis.core.entity.AbstractRecordEntity;
import jakarta.persistence.Column;
import io.ontoaxis.core.Auditable;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * 角色实体
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
@Table(name = "sys_role", comment = "系统角色表")
public class SysRole extends AbstractRecordEntity implements Auditable {

	/**
	 * 稳定角色编码，system_admin 为预置系统管理员角色。
	 */
	@Column(name = "code", length = 64, nullable = false, comment = "编号")
	private String code;

	/**
	 * 角色中文显示名称。
	 */
	@Column(name = "name", length = 128, nullable = false, comment = "名称")
	private String name;

	/**
	 * 角色是否启用，停用后角色及其权限不参与有效授权判定。
	 */
	@Column(name = "enabled", nullable = false, comment = "是否启用")
	private Boolean enabled;

	/**
	 * 是否为系统预置角色，不代表自动拥有全部权限。
	 */
	@Column(name = "builtin", nullable = false, comment = "是否为系统预置角色")
	private Boolean builtin;

	/**
	 * 角色属性编辑和整批权限替换的乐观并发版本，成员增量变更不推进。
	 */
	@Version
	@Column(name = "version", nullable = false, comment = "乐观并发版本")
	private Long version;

	/**
	 * @return 稳定角色编码，system_admin 为预置系统管理员角色
	 */
	public String getCode() {
		return this.code;
	}

	/**
	 * @param code 稳定角色编码，system_admin 为预置系统管理员角色
	 */
	public void setCode(String code) {
		this.code = code;
	}

	/**
	 * @return 角色中文显示名称
	 */
	public String getName() {
		return this.name;
	}

	/**
	 * @param name 角色中文显示名称
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return 角色是否启用，停用后角色及其权限不参与有效授权判定
	 */
	public Boolean getEnabled() {
		return this.enabled;
	}

	/**
	 * @param enabled 角色是否启用，停用后角色及其权限不参与有效授权判定
	 */
	public void setEnabled(Boolean enabled) {
		this.enabled = enabled;
	}

	/**
	 * @return 是否为系统预置角色，不代表自动拥有全部权限
	 */
	public Boolean getBuiltin() {
		return this.builtin;
	}

	/**
	 * @param builtin 是否为系统预置角色，不代表自动拥有全部权限
	 */
	public void setBuiltin(Boolean builtin) {
		this.builtin = builtin;
	}

	/**
	 * @return 角色属性编辑和整批权限替换的乐观并发版本，成员增量变更不推进
	 */
	public Long getVersion() {
		return this.version;
	}

	/**
	 * @param version 角色属性编辑和整批权限替换的乐观并发版本，成员增量变更不推进
	 */
	public void setVersion(Long version) {
		this.version = version;
	}

}
