package io.ontoaxis.aip.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 助手版本摘要。
 *
 * @param id 助手标识
 * @param name 名称
 * @param description 说明
 * @param avatar 头像符号
 * @param version 修订版本号
 * @param release 最近发布的版本号，未发布为零
 * @param changed 是否尚未发布
 * @param note 保存说明
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentSummaryDTO(String id, String name, String description, String avatar, long version, long release,
		boolean changed, String note, RecordAuditDTO audit) {

}
