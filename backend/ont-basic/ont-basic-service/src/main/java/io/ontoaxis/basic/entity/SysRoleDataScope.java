package io.ontoaxis.basic.entity;

import jakarta.persistence.Column;
import io.ontoaxis.core.Auditable;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * 映射 sys_role_data_scope 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
@Table(name = "sys_role_data_scope", comment = "系统角色数据范围表")
public class SysRoleDataScope extends io.ontoaxis.core.entity.AbstractRecordEntity implements Auditable {

	/** 所属角色，角色删除时级联移除范围。 */
	@Column(name = "role_id", length = 50, nullable = false, comment = "所属角色，角色删除时级联移除范围")
	private String roleId;

	/** 数据范围绑定的可信身份平台签发者。 */
	@Column(name = "issuer", length = 512, nullable = false, comment = "数据范围绑定的可信身份平台签发者")
	private String issuer;

	/** 个人、部门、部门及下级、全部或自定义数据可见范围。 */
	@Column(name = "mode", length = 32, nullable = false, comment = "个人、部门、部门及下级、全部或自定义数据可见范围")
	private String mode;

	/** 独立并发版本，防止范围整体保存时覆盖他人修改。 */
	@Version
	@Column(name = "version", nullable = false, comment = "独立并发版本，防止范围整体保存时覆盖他人修改")
	private Long version;

	/** JPA实例化入口，业务使用仓储创建并映射不可变快照。 */
	public SysRoleDataScope() {
	}

	/**
	 * @return 所属角色，角色删除时级联移除范围
	 */
	public String getRoleId() {
		return this.roleId;
	}

	/**
	 * @param roleId 所属角色，角色删除时级联移除范围
	 */
	public void setRoleId(String roleId) {
		this.roleId = roleId;
	}

	/**
	 * @return 数据范围绑定的可信身份平台签发者
	 */
	public String getIssuer() {
		return this.issuer;
	}

	/**
	 * @param issuer 数据范围绑定的可信身份平台签发者
	 */
	public void setIssuer(String issuer) {
		this.issuer = issuer;
	}

	/**
	 * @return 个人、部门、部门及下级、全部或自定义数据可见范围
	 */
	public String getMode() {
		return this.mode;
	}

	/**
	 * @param mode 个人、部门、部门及下级、全部或自定义数据可见范围
	 */
	public void setMode(String mode) {
		this.mode = mode;
	}

	/**
	 * @return 独立并发版本，防止范围整体保存时覆盖他人修改
	 */
	public Long getVersion() {
		return this.version;
	}

	/**
	 * @param version 独立并发版本，防止范围整体保存时覆盖他人修改
	 */
	public void setVersion(Long version) {
		this.version = version;
	}

}
