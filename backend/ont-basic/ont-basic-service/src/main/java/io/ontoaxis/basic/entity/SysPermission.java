package io.ontoaxis.basic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 映射 sys_permission 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
@Table(name = "sys_permission", comment = "系统权限表")
public class SysPermission extends io.ontoaxis.core.entity.AbstractRecordEntity {

	/** 稳定功能权限编码，如 system:authorization:manage。 */
	@Column(name = "code", length = 128, nullable = false, comment = "稳定功能权限编码，如 system:authorization:manage")
	private String code;

	/** 权限中文显示名称。 */
	@Column(name = "name", length = 128, nullable = false, comment = "权限中文显示名称")
	private String name;

	/** 权限是否启用，停用后关联角色不再提供该权限。 */
	@Column(name = "enabled", nullable = false, comment = "权限是否启用，停用后关联角色不再提供该权限")
	private Boolean enabled;

	/** JPA实例化入口，业务使用仓储创建并映射不可变快照。 */
	public SysPermission() {
	}

	/**
	 * @return 稳定功能权限编码，如 system:authorization:manage
	 */
	public String getCode() {
		return this.code;
	}

	/**
	 * @param code 稳定功能权限编码，如 system:authorization:manage
	 */
	public void setCode(String code) {
		this.code = code;
	}

	/**
	 * @return 权限中文显示名称
	 */
	public String getName() {
		return this.name;
	}

	/**
	 * @param name 权限中文显示名称
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return 权限是否启用，停用后关联角色不再提供该权限
	 */
	public Boolean getEnabled() {
		return this.enabled;
	}

	/**
	 * @param enabled 权限是否启用，停用后关联角色不再提供该权限
	 */
	public void setEnabled(Boolean enabled) {
		this.enabled = enabled;
	}

}
