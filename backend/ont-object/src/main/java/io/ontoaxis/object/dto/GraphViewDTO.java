package io.ontoaxis.object.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 当前负责人保存的关系分析条件。
 *
 * @param id 视图标识
 * @param name 视图名称
 * @param query 逐跳关系与终点筛选，失效时为空
 * @param table 是否使用表格展示
 * @param audit 创建记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record GraphViewDTO(String id, String name, GraphQueryDTO query, boolean table, RecordAuditDTO audit) {
}
