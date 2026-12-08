package io.ontoaxis.core;

/**
 * 支持值的接口; 比如获取枚举值等
 *
 * @author 乌草坡
 * @since 0.4.0
 */
public interface SupportValue<T> {

	/**
	 * 获取值；比如返回枚举的值等
	 * @return 返回值
	 */
	T getValue();

}
