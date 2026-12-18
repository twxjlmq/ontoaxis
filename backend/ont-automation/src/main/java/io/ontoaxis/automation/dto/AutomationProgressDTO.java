package io.ontoaxis.automation.dto;

/**
 * 单次领取的受控步骤摘要，不包含函数值、事件快照或动作参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationProgressDTO(String status, String message, String functionStatus, String actionStatus,
		String notificationStatus, int failures, int delaySeconds) {
}
