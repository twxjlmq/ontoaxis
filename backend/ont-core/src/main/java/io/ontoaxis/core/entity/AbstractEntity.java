package io.ontoaxis.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

/**
 * 映射String稳定主键；仓储在新增时生成标识，也支持初始化脚本指定稳定ID。
 *
 * @author 乌草坡
 * @since 0.4.0
 */
@MappedSuperclass
public abstract class AbstractEntity implements BaseEntity {

	private String id;

	@Override
	@Id
	@Column(name = "id", length = 50, nullable = false, unique = true, comment = "ID")
	public String getId() {
		return id;
	}

	@Override
	public void setId(String id) {
		this.id = id;
	}

}
