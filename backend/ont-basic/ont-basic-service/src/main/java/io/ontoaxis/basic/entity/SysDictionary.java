package io.ontoaxis.basic.entity;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.entity.AbstractRecordEntity;

/**
 * 系统字典树节点。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "sys_dictionary", comment = "系统字典树节点")
public class SysDictionary extends AbstractRecordEntity implements Auditable {

	@Column(name = "code", length = 64, nullable = false, updatable = false, comment = "稳定字典编码")
	private String code;

	@Column(name = "name", length = 80, nullable = false, comment = "字典名称")
	private String name;

	@Column(name = "enabled", nullable = false, comment = "是否开放新选择")
	private Boolean enabled;

	@Column(name = "sort_order", nullable = false, comment = "显示顺序")
	private Integer sortOrder;

	@Column(name = "parent_id", length = 50, comment = "直接上级")
	private String parentId;

	@Column(name = "remark", length = 500, comment = "备注")
	private String remark;

	/**
	 * @return 稳定字典编码
	 */
	public String getCode() {
		return this.code;
	}

	/**
	 * @param code 稳定字典编码
	 */
	public void setCode(String code) {
		this.code = code;
	}

	/**
	 * @return 字典名称
	 */
	public String getName() {
		return this.name;
	}

	/**
	 * @param name 字典名称
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return 是否开放新选择
	 */
	public Boolean getEnabled() {
		return this.enabled;
	}

	/**
	 * @param enabled 是否开放新选择
	 */
	public void setEnabled(Boolean enabled) {
		this.enabled = enabled;
	}

	/**
	 * @return 显示顺序
	 */
	public Integer getSortOrder() {
		return this.sortOrder;
	}

	/**
	 * @param sortOrder 显示顺序
	 */
	public void setSortOrder(Integer sortOrder) {
		this.sortOrder = sortOrder;
	}

	/**
	 * @return 直接上级
	 */
	public String getParentId() {
		return this.parentId;
	}

	/**
	 * @param parentId 直接上级
	 */
	public void setParentId(String parentId) {
		this.parentId = parentId;
	}

	/**
	 * @return 备注
	 */
	public String getRemark() {
		return this.remark;
	}

	/**
	 * @param remark 备注
	 */
	public void setRemark(String remark) {
		this.remark = remark;
	}

}
