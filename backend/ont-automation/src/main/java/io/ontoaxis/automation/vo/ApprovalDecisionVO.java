package io.ontoaxis.automation.vo;

import java.time.Instant;
import io.ontoaxis.automation.dto.ApprovalDecisionDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 每一级已提交的审批决定。
 *
 * @param subject 审批人主体标识
 * @param name 审批人姓名
 * @param approve 是否通过
 * @param comment 意见
 * @param decidedAt 决定时间
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "每一级已提交的审批决定")
public record ApprovalDecisionVO(
		@Schema(description = "审批人主体标识", requiredMode = Schema.RequiredMode.REQUIRED) String subject,
		@Schema(description = "审批人姓名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "是否通过", requiredMode = Schema.RequiredMode.REQUIRED) boolean approve,
		@Schema(description = "意见", requiredMode = Schema.RequiredMode.REQUIRED) String comment,
		@Schema(description = "决定时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant decidedAt) {

	/**
	 * @param source 审批业务数据
	 * @return 供审批页面展示的记录
	 */
	public static ApprovalDecisionVO from(ApprovalDecisionDTO source) {
		return new ApprovalDecisionVO(source.subject(), source.name(), source.approve(), source.comment(),
				source.decidedAt());
	}
}
