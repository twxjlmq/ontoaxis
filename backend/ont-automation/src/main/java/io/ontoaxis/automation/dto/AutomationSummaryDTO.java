package io.ontoaxis.automation.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 自动化规则摘要。
 *
 * @param id 规则标识
 * @param name 规则名称
 * @param description 说明
 * @param owner 负责人和执行人
 * @param version 工作版本
 * @param release 发布序号，未发布时为零
 * @param changed 是否有未发布的变动
 * @param enabled 该版本是否启用
 * @param audit 创建和最近更新记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationSummaryDTO(String id, String name, String description, String owner, long version, long release,
		boolean changed, boolean enabled, RecordAuditDTO audit) {

}
