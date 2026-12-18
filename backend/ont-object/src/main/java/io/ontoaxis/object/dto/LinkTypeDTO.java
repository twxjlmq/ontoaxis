package io.ontoaxis.object.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 关联类型版本。
 *
 * @param id 关联类型标识
 * @param version 定义版本
 * @param sourceTypeName 来源类型名称
 * @param targetTypeName 目标类型名称
 * @param definition 映射与基数
 * @param audit 记录审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record LinkTypeDTO(String id, long version, String sourceTypeName, String targetTypeName,
		LinkDefinitionDTO definition, RecordAuditDTO audit) {
}
