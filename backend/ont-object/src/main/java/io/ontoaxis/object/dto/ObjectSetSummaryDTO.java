package io.ontoaxis.object.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 个人对象集合目录。
 *
 * @param id 集合标识
 * @param typeId 固定类型
 * @param name 集合名称
 * @param description 集合说明
 * @param kind 集合种类
 * @param version 集合版本
 * @param audit 审计记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSetSummaryDTO(String id, String typeId, String name, String description, String kind, long version,
		RecordAuditDTO audit) {
}
