package io.ontoaxis.basic.entity;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import io.ontoaxis.basic.dto.DictionaryItemDTO;
import io.ontoaxis.core.entity.AbstractEntity;

/**
 * 字典的子项，以字典内稳定的上级编码关联多层选项。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = "sys_dictionary_item", comment = "字典项")
public class SysDictionaryItem extends AbstractEntity {

	@Column(name = "code", length = 64, nullable = false, updatable = false, comment = "稳定编码")
	private String code;

	@Column(name = "name", length = 80, nullable = false, comment = "字典项名称")
	private String name;

	@Column(name = "enabled", nullable = false, comment = "是否启用")
	private boolean enabled;

	@Column(name = "sort_order", nullable = false, comment = "同级排序")
	private int sortOrder;

	@Column(name = "parent_code", length = 64, comment = "同字典上级编码")
	private String parentCode;

	/**
	 * @param item 通过归属和层级校验的字典项
	 */
	public void apply(DictionaryItemDTO item) {
		if (getId() == null) {
			setId(item.id());
			this.code = item.code();
		}
		this.name = item.name();
		this.sortOrder = item.sortOrder();
		this.enabled = item.enabled();
		this.parentCode = item.parentCode();
	}

	/**
	 * @return 包含上级引用的字典项
	 */
	public DictionaryItemDTO snapshot() {
		return new DictionaryItemDTO(getId(), this.code, this.name, this.enabled, this.sortOrder, this.parentCode);
	}

}
