package io.ontoaxis.aip.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * AI 函数修订摘要。
 *
 * @param id 标识
 * @param name 名称
 * @param description 说明
 * @param version 修订号
 * @param release 最近发布修订号，未发布为零
 * @param note 修订说明
 * @param published 本修订是否已发布
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record AiLogicSummaryDTO(String id, String name, String description, long version, long release, String note,
		boolean published, RecordAuditDTO audit) {
}
