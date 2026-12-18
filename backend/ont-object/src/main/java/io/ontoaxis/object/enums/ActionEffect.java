package io.ontoaxis.object.enums;

/**
 * 动作可提交的单条变更规则。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum ActionEffect {

	/** 新建对象。 */
	CREATE,
	/** 修改属性，包括受条件约束的状态变更。 */
	EDIT,
	/** 删除对象。 */
	DELETE,
	/** 建立关联。 */
	LINK,
	/** 解除关联。 */
	UNLINK

}
