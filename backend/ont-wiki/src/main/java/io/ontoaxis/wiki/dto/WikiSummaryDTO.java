package io.ontoaxis.wiki.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 知识摘要。
 *
 * @param id 词条标识
 * @param title 词条标题
 * @param topic 目录主题
 * @param category 知识类别
 * @param status 词条状态
 * @param version 工作版本
 * @param release 发布序号
 * @param comment 最近处理意见
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record WikiSummaryDTO(String id, String title, String topic, String category, String status, long version,
		long release, String comment, RecordAuditDTO audit) {
}
