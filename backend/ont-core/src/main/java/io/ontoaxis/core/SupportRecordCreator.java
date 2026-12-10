package io.ontoaxis.core;

/**
 * 支持记录创建人相关的接口
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SupportRecordCreator extends SupportCreateTime {

	/**
	 * 获取创建人
	 * @return 创建人
	 */
	String getCreator();

	/**
	 * 设置创建人
	 * @param creator 创建人
	 */
	void setCreator(String creator);

	/**
	 * 获取创建人ID
	 * @return 创建人ID
	 */
	String getCreatorId();

	/**
	 * 设置创建人ID
	 * @param creatorId 创建人ID
	 */
	void setCreatorId(String creatorId);

}
