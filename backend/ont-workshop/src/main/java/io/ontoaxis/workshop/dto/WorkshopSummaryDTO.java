package io.ontoaxis.workshop.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 应用摘要。
 *
 * @param id 应用标识
 * @param name 应用名称
 * @param description 应用说明
 * @param version 工作版本
 * @param release 发布序号，未发布为零
 * @param changed 是否有未发布更改
 * @param audit 创建与更新信息，历史发布只含创建信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopSummaryDTO(String id, String name, String description, long version, long release,
		boolean changed, RecordAuditDTO audit) {

}
