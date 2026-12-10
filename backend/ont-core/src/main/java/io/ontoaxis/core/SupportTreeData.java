package io.ontoaxis.core;

/**
 * 树型数据结构
 *
 * @author 乌草坡
 * @since 0.4.0
 */
public interface SupportTreeData {

	/**
	 * 获取名称
	 * @return 名称
	 */
	String getName();

	/**
	 * 设置名称
	 * @param name 名称
	 */
	void setName(String name);

	/**
	 * 获取父ID
	 * @return 父ID
	 */
	String getParentId();

	/**
	 * 设置父ID
	 * @param parentId 父ID
	 */
	void setParentId(String parentId);

	/**
	 * 获取序号
	 * @return 序号
	 */
	Integer getSortOrder();

	/**
	 * 设置序号
	 * @param sortOrder 序号
	 */
	void setSortOrder(Integer sortOrder);

}
