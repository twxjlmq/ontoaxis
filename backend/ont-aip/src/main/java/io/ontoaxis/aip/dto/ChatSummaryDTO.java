package io.ontoaxis.aip.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 个人会话。
 *
 * @param id 会话标识
 * @param title 标题
 * @param version 工作版本
 * @param audit 创建与更新记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record ChatSummaryDTO(String id, String title, long version, RecordAuditDTO audit) {
}
