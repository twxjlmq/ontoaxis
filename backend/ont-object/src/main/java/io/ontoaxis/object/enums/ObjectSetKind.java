package io.ontoaxis.object.enums;

/**
 * 保存的对象集合，固定集合只固定成员，不固定其属性。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum ObjectSetKind {

	/** 依当前数据计算筛选条件。 */
	DYNAMIC,

	/** 保留创建版本时选择的成员。 */
	STATIC

}
