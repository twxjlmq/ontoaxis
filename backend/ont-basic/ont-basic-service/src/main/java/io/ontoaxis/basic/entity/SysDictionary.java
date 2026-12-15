package io.ontoaxis.basic.entity;

import java.util.List;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.ontoaxis.basic.dto.DictionaryItemDTO;
import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 系统字典当前定义，选项和类型共用乐观版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "sys_dictionary", comment = "系统字典当前定义，选项和类型共用乐观版本")
public class SysDictionary extends AbstractRecordEntity implements Auditable {

	@Column(name = "code", length = 64, nullable = false, updatable = false, comment = "稳定字典编码")
	private String code;

	@Column(name = "name", length = 80, nullable = false, comment = "字典名称")
	private String name;

	@Column(name = "enabled", nullable = false, comment = "是否开放新选择")
	private Boolean enabled;

	@Column(name = "sort_order", nullable = false, comment = "显示顺序")
	private Integer sortOrder;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "items", nullable = false, comment = "同一版本的有限字典项")
	private List<DictionaryItemDTO> items;

	@Column(name = "published_version", nullable = false, comment = "最近发布的版本，未发布为零")
	private Integer publishedVersion;

	@Version
	@Column(name = "version", nullable = false, comment = "字典乐观锁版本")
	private Integer version;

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
	 * @return 同一版本的有限字典项
	 */
	public List<DictionaryItemDTO> getItems() {
		return this.items;
	}

	/**
	 * @param items 同一版本的有限字典项
	 */
	public void setItems(List<DictionaryItemDTO> items) {
		this.items = items;
	}

	/**
	 * @return 最近发布的版本，未发布为零
	 */
	public Integer getPublishedVersion() {
		return this.publishedVersion;
	}

	/**
	 * @param publishedVersion 最近发布的版本，未发布为零
	 */
	public void setPublishedVersion(Integer publishedVersion) {
		this.publishedVersion = publishedVersion;
	}

	/**
	 * @return 字典乐观锁版本
	 */
	public Integer getVersion() {
		return this.version;
	}

	/**
	 * @param version 字典乐观锁版本
	 */
	public void setVersion(Integer version) {
		this.version = version;
	}

}
