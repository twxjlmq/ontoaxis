package io.ontoaxis.core;

/**
 * 支持记录更新人相关属性（字段）的接口
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SupportRecordUpdater extends SupportUpdateTime {

	/**
	 * 获取更新人
	 * @return 更新人
	 */
	String getUpdater();

	/**
	 * 设置更新人
	 * @param updater 更新人
	 */
	void setUpdater(String updater);

	/**
	 * 获取更新人ID
	 * @return 更新人ID
	 */
	String getUpdaterId();

	/**
	 * 设置更新人ID
	 * @param updaterId 更新人ID
	 */
	void setUpdaterId(String updaterId);

}
