package io.ontoaxis.logic.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 函数摘要。
 *
 * @param id 函数标识
 * @param code 函数 API 名称
 * @param name 显示名称
 * @param description 函数说明
 * @param owner 负责人
 * @param version 工作定义版本
 * @param release 发布序号，零表示未发布
 * @param changed 存在未发布变动
 * @param audit 记录审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicSummaryDTO(String id, String code, String name, String description, String owner, long version,
		long release, boolean changed, RecordAuditDTO audit) {

}
