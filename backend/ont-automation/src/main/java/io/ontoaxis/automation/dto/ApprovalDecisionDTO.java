package io.ontoaxis.automation.dto;

import java.time.Instant;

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

public record ApprovalDecisionDTO(String subject, String name, boolean approve, String comment, Instant decidedAt) {

}
