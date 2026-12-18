package io.ontoaxis.automation.vo;

import java.time.Instant;
import java.util.List;
import io.ontoaxis.automation.dto.AutomationApprovalDTO;
import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "参与的自动化审批及当前执行状态")
public record AutomationApprovalVO(
		@Schema(description = "审批请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "自动化运行标识", requiredMode = Schema.RequiredMode.REQUIRED) String runId,
		@Schema(description = "规则名称", requiredMode = Schema.RequiredMode.REQUIRED) String ruleName,
		@Schema(description = "发布序号", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "审批步骤名称", requiredMode = Schema.RequiredMode.REQUIRED) String stepName,
		@Schema(description = "触发源类型", requiredMode = Schema.RequiredMode.REQUIRED) String triggerType,
		@Schema(description = "当前步骤之后按配置顺序可能执行的步骤名称",
				requiredMode = Schema.RequiredMode.REQUIRED) List<String> followingSteps,
		@Schema(description = "申请人", requiredMode = Schema.RequiredMode.REQUIRED) String applicant,
		@Schema(description = "当前审批级别", requiredMode = Schema.RequiredMode.REQUIRED) int level,
		@Schema(description = "总级数", requiredMode = Schema.RequiredMode.REQUIRED) int levels,
		@Schema(description = "审批状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "当前用户能否处理", requiredMode = Schema.RequiredMode.REQUIRED) boolean canDecide,
		@Schema(description = "自动化运行状态", requiredMode = Schema.RequiredMode.REQUIRED) String executionStatus,
		@Schema(description = "申请时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant createTime,
		@Schema(description = "按处理顺序排列的审批决定",
				requiredMode = Schema.RequiredMode.REQUIRED) List<ApprovalDecisionVO> decisions) {

	/**
	 * @param source 审批业务数据
	 * @return 供审批页面展示的记录
	 */
	public static AutomationApprovalVO from(AutomationApprovalDTO source) {
		return new AutomationApprovalVO(source.id(), source.runId(), source.ruleName(), source.release(),
				source.stepName(), source.triggerType(), source.followingSteps(), source.applicant(), source.level(),
				source.levels(), source.status(), source.canDecide(), source.executionStatus(), source.createTime(),
				source.decisions().stream().map(ApprovalDecisionVO::from).toList());
	}
}
