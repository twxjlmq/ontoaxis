package io.ontoaxis.core;

import java.time.LocalDateTime;

/**
 * @author 乌草坡
 * @since 0.4.0
 */
public interface SupportCreateTime {

	/**
	 * 获取创建时间
	 * @return 创建时间
	 */
	LocalDateTime getCreateTime();

	/**
	 * 设置创建时间
	 * @param createTime 创建时间
	 */
	void setCreateTime(LocalDateTime createTime);

}
