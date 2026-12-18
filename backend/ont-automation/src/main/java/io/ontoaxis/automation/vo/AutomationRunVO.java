package io.ontoaxis.automation.vo;

import java.util.List;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.automation.dto.AutomationRunDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 自动化运行摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "自动化运行摘要")
public record AutomationRunVO(@Schema(description = "运行标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "规则标识", requiredMode = Schema.RequiredMode.REQUIRED) String ruleId,
		@Schema(description = "发布序号", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "来源对象或数据集", requiredMode = Schema.RequiredMode.REQUIRED) String eventId,
		@Schema(description = "事件版本", requiredMode = Schema.RequiredMode.REQUIRED) long eventVersion,
		@Schema(description = "触发事件", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "执行状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "执行摘要", requiredMode = Schema.RequiredMode.REQUIRED) String message,
		@Schema(description = "累计领取次数", requiredMode = Schema.RequiredMode.REQUIRED) int attempts,
		@Schema(description = "函数状态", requiredMode = Schema.RequiredMode.REQUIRED) String functionStatus,
		@Schema(description = "动作状态", requiredMode = Schema.RequiredMode.REQUIRED) String actionStatus,
		@Schema(description = "通知状态", requiredMode = Schema.RequiredMode.REQUIRED) String notificationStatus,
		@Schema(description = "执行人和时间", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit,
		@Schema(description = "步骤进度", requiredMode = Schema.RequiredMode.REQUIRED) List<AutomationStepRunVO> steps) {
	/**
	 * @return 自动化运行摘要
	 */
	public static AutomationRunVO from(AutomationRunDTO item) {
		return new AutomationRunVO(item.id(), item.ruleId(), item.release(), item.eventId(), item.eventVersion(),
				item.kind(), item.status(), item.message(), item.attempts(), item.functionStatus(), item.actionStatus(),
				item.notificationStatus(), item.audit(), item.steps().stream().map(AutomationStepRunVO::from).toList());
	}
}
