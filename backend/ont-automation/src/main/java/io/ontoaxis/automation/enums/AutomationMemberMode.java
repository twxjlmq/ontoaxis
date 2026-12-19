package io.ontoaxis.automation.enums;

/**
 * 集合计划的触发单位。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum AutomationMemberMode {

	/** 依集合数量阈值判定。 */
	COUNT,

	/** 每次处理所有当前成员。 */
	EACH,

	/** 仅处理新进入的成员。 */
	ENTER,

	/** 仅处理本次退出的成员。 */
	EXIT

}
