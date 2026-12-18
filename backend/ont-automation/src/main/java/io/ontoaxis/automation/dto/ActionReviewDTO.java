package io.ontoaxis.automation.dto;

import java.time.Instant;

/**
 * 审核列表中的动作申请。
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
public record ActionReviewDTO(String id, String name, String applicant, String status, String comment,
		Instant createTime, String summary, boolean canDecide, String executionStatus, String executionMessage) {
}
