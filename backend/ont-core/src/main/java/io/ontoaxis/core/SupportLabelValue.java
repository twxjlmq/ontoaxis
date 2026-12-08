package io.ontoaxis.core;

/**
 * 支持Label value的接口
 *
 * @author 乌草坡
 * @since 0.4.0
 */
public interface SupportLabelValue<T> extends SupportValue<T> {

	/**
	 * 获取label的内容
	 * @return 返回label内容
	 */
	String getLabel();

}
