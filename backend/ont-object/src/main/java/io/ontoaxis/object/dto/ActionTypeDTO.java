package io.ontoaxis.object.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 动作类型版本。
 *
 * @param id 动作类型标识
 * @param version 版本
 * @param typeName 适用对象类型名称
 * @param definition 动作定义
 * @param audit 创建和更新记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record ActionTypeDTO(String id, long version, String typeName, ActionDefinitionDTO definition,
		RecordAuditDTO audit) {
}
