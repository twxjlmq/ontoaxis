package io.ontoaxis.basic.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 字典节点快照。
 *
 * @param id 字典标识
 * @param code 稳定编码
 * @param name 字典名称
 * @param enabled 是否启用
 * @param sortOrder 显示顺序
 * @param parentId 上级标识，根节点为空
 * @param remark 备注
 * @param hasChildren 管理列表中是否有下级，其他场景为空
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record DictionaryDTO(String id, String code, String name, boolean enabled, int sortOrder, String parentId,
		String remark, Boolean hasChildren, RecordAuditDTO audit) {
}
