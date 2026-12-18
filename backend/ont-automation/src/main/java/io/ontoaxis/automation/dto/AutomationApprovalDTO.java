package io.ontoaxis.automation.dto;

import java.time.Instant;
import java.util.List;

/**
 * 参与的自动化审批及当前执行状态。
 *
 * @param id 审批请求标识
 * @param runId 自动化运行标识
 * @param ruleName 规则名称
 * @param release 发布序号
 * @param stepName 审批步骤名称
 * @param triggerType 触发源类型
 * @param followingSteps 当前步骤之后按配置顺序可能执行的步骤名称
 * @param applicant 申请人
 * @param level 当前审批级别
 * @param levels 总级数
 * @param status 审批状态
 * @param canDecide 当前用户能否处理
 * @param executionStatus 自动化运行状态
 * @param createTime 申请时间
 * @param decisions 按处理顺序排列的审批决定
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationApprovalDTO(String id, String runId, String ruleName, long release, String stepName,
		String triggerType, List<String> followingSteps, String applicant, int level, int levels, String status,
		boolean canDecide, String executionStatus, Instant createTime, List<ApprovalDecisionDTO> decisions) {

}
