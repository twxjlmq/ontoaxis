package io.ontoaxis.automation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import io.ontoaxis.automation.dto.ActionReviewDTO;

/**
 * 动作审核申请及业务执行状态。
 *
 * @param id 动作请求标识
 * @param name 动作名称
 * @param applicant 申请人
 * @param status 审核状态
 * @param comment 审核意见
 * @param createTime 申请时间
 * @param summary 变更摘要
 * @param canDecide 是否可处理或重试回调
 * @param executionMessage 业务执行提示
 * @param executionStatus 业务执行状态
 * @author 乌草坡
 * @since 0.1.0
 */
public record ActionReviewVO(@Schema(description = "动作请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "动作名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "申请人", requiredMode = Schema.RequiredMode.REQUIRED) String applicant,
		@Schema(description = "审核状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "审核意见", requiredMode = Schema.RequiredMode.REQUIRED) String comment,
		@Schema(description = "申请时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant createTime,
		@Schema(description = "变更摘要", requiredMode = Schema.RequiredMode.REQUIRED) String summary,
		@Schema(description = "是否可处理或重试回调", requiredMode = Schema.RequiredMode.REQUIRED) boolean canDecide,
		@Schema(description = "业务执行状态", requiredMode = Schema.RequiredMode.REQUIRED) String executionStatus,
		@Schema(description = "业务执行提示", requiredMode = Schema.RequiredMode.REQUIRED) String executionMessage) {

	/**
	 * @param item 已按参与人过滤的审核记录
	 * @return 面向审核界面的结果
	 */
	public static ActionReviewVO from(ActionReviewDTO item) {
		return new ActionReviewVO(item.id(), item.name(), item.applicant(), item.status(), item.comment(),
				item.createTime(), item.summary(), item.canDecide(), item.executionStatus(), item.executionMessage());
	}
}
