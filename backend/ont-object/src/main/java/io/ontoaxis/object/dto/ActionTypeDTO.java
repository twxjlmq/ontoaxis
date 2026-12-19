package io.ontoaxis.object.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 动作类型版本。
 *
 * @param id 动作类型标识
 * @param version 版本
 * @param typeName 适用对象类型名称
 * @param definition 动作定义
 * @param audit 创建和更新记录，受保护的调用目录不返回
 * @param targetTypeId 关联目标类型，普通动作或管理视图为空
 * @param forwardName 正向关联名称，普通动作或管理视图为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record ActionTypeDTO(String id, long version, String typeName, ActionDefinitionDTO definition,
		RecordAuditDTO audit, String targetTypeId, String forwardName) {
	/** 普通动作不需要关联信息。 */
	public ActionTypeDTO {
		targetTypeId = targetTypeId == null ? "" : targetTypeId;
		forwardName = forwardName == null ? "" : forwardName;
	}

	/** 管理详情和历史快照不附加运行时关联信息。 */
	public ActionTypeDTO(String id, long version, String typeName, ActionDefinitionDTO definition,
			RecordAuditDTO audit) {
		this(id, version, typeName, definition, audit, "", "");
	}
}
