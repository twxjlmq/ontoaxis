package io.ontoaxis.core;

import java.time.LocalDateTime;

/**
 * @author 乌草坡
 * @since 0.4.0
 */
public interface SupportUpdateTime {

	/**
	 * 获取更新时间
	 * @return 更新时间
	 */
	LocalDateTime getUpdateTime();

	/**
	 * 设置更新时间
	 * @param updateTime 更新时间
	 */
	void setUpdateTime(LocalDateTime updateTime);

}
