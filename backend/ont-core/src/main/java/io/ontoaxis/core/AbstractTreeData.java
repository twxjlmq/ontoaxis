package io.ontoaxis.core;

/**
 * 树型数据抽象类
 *
 * @author 乌草坡
 * @since 0.4.0
 */
public abstract class AbstractTreeData implements SupportTreeData {

	private String name;

	private String parentId;

	private Integer sortOrder;

	@Override
	public String getName() {
		return name;
	}

	@Override
	public void setName(String name) {
		this.name = name;
	}

	@Override
	public String getParentId() {
		return parentId;
	}

	@Override
	public void setParentId(String parentId) {
		this.parentId = parentId;
	}

	@Override
	public Integer getSortOrder() {
		return sortOrder;
	}

	@Override
	public void setSortOrder(Integer sortOrder) {
		this.sortOrder = sortOrder;
	}

}
