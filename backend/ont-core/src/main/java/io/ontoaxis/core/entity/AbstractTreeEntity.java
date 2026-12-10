package io.ontoaxis.core.entity;

import io.ontoaxis.core.AbstractTreeData;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.ColumnDefault;

/**
 * 树型结构的抽象实体类
 *
 * @author 乌草坡
 * @since 0.4.0
 */
@MappedSuperclass
public abstract class AbstractTreeEntity extends AbstractTreeData {

	@Override
	@Column(name = "name", length = 50, nullable = false, comment = "名称")
	public String getName() {
		return super.getName();
	}

	@Override
	@Column(name = "parent_id", length = 50, nullable = false, comment = "父ID")
	@ColumnDefault("'0'")
	public String getParentId() {
		return super.getParentId();
	}

	@Override
	@Column(name = "sort_order", nullable = false, comment = "序号")
	@ColumnDefault("0")
	public Integer getSortOrder() {
		return super.getSortOrder();
	}

}
