package io.ontoaxis.core;

/**
 * 支持label--value -- description格式的接口
 *
 * @author 乌草坡
 * @since 0.4.0
 */
public interface SupportLabelValueDescription<T> extends SupportLabelValue<T> {

	/**
	 * 获取描述
	 * @return 返回描述
	 */
	String getDescription();

}
