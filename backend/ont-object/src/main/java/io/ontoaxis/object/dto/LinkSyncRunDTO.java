package io.ontoaxis.object.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;
import java.time.Instant;
import java.util.List;

/**
 * 关联同步与匹配报告。
 *
 * @param id 运行标识
 * @param typeId 关联类型标识
 * @param release 关联版本
 * @param status 运行状态
 * @param preview 仅比较差异
 * @param matched 有效匹配数
 * @param created 新建数量
 * @param ended 终止数量
 * @param issues 断链及质量诊断
 * @param startedAt 启动时间
 * @param finishedAt 结束时间，可空
 * @param audit 记录审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record LinkSyncRunDTO(String id, String typeId, long release, String status, boolean preview, int matched,
		int created, int ended, List<String> issues, Instant startedAt, Instant finishedAt, RecordAuditDTO audit) {
}
