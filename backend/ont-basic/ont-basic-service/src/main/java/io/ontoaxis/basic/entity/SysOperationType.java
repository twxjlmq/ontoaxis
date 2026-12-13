package io.ontoaxis.basic.entity;

import jakarta.persistence.Column;
import io.ontoaxis.core.Auditable;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * 映射 sys_operation_type 的JPA持久化状态，不直接作为HTTP响应或变更事件快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@jakarta.persistence.Access(jakarta.persistence.AccessType.FIELD)
@Table(name = "sys_operation_type", comment = "系统操作类型表")
public class SysOperationType extends io.ontoaxis.core.entity.AbstractRecordEntity implements Auditable {

	/** 不可变稳定语义编码。 */
	@Column(name = "code", length = 64, nullable = false, comment = "不可变稳定语义编码")
	private String code;

	/** 操作类型展示名称。 */
	@Column(name = "name", length = 80, nullable = false, comment = "操作类型展示名称")
	private String name;

	/** 操作语义说明。 */
	@Column(name = "description", length = 500, nullable = false, comment = "操作语义说明")
	private String description;

	/** 是否系统内置，内置不可删除。 */
	@Column(name = "builtin", nullable = false, comment = "是否系统内置，内置不可删除")
	private Boolean builtin;

	/** 是否允许新增引用，停用不改变已有绑定。 */
	@Column(name = "enabled", nullable = false, comment = "是否允许新增引用，停用不改变已有绑定")
	private Boolean enabled;

	/** 稳定列表排序值。 */
	@Column(name = "sort_order", nullable = false, comment = "稳定列表排序值")
	private Integer sortOrder;

	/** 乐观锁版本。 */
	@Version
	@Column(name = "version", nullable = false, comment = "乐观锁版本")
	private Integer version;

	/** JPA实例化入口，业务使用仓储创建并映射不可变快照。 */
	public SysOperationType() {
	}

	/**
	 * @return 不可变稳定语义编码
	 */
	public String getCode() {
		return this.code;
	}

	/**
	 * @param code 不可变稳定语义编码
	 */
	public void setCode(String code) {
		this.code = code;
	}

	/**
	 * @return 操作类型展示名称
	 */
	public String getName() {
		return this.name;
	}

	/**
	 * @param name 操作类型展示名称
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return 操作语义说明
	 */
	public String getDescription() {
		return this.description;
	}

	/**
	 * @param description 操作语义说明
	 */
	public void setDescription(String description) {
		this.description = description;
	}

	/**
	 * @return 是否系统内置，内置不可删除
	 */
	public Boolean getBuiltin() {
		return this.builtin;
	}

	/**
	 * @param builtin 是否系统内置，内置不可删除
	 */
	public void setBuiltin(Boolean builtin) {
		this.builtin = builtin;
	}

	/**
	 * @return 是否允许新增引用，停用不改变已有绑定
	 */
	public Boolean getEnabled() {
		return this.enabled;
	}

	/**
	 * @param enabled 是否允许新增引用，停用不改变已有绑定
	 */
	public void setEnabled(Boolean enabled) {
		this.enabled = enabled;
	}

	/**
	 * @return 稳定列表排序值
	 */
	public Integer getSortOrder() {
		return this.sortOrder;
	}

	/**
	 * @param sortOrder 稳定列表排序值
	 */
	public void setSortOrder(Integer sortOrder) {
		this.sortOrder = sortOrder;
	}

	/**
	 * @return 乐观锁版本
	 */
	public Integer getVersion() {
		return this.version;
	}

	/**
	 * @param version 乐观锁版本
	 */
	public void setVersion(Integer version) {
		this.version = version;
	}

}
