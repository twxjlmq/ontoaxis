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
 * @param retryOf 原失败运行号，首次运行为空串
 * @param matched 有效匹配数
 * @param created 新建数量
 * @param ended 终止数量
 * @param issues 断链及质量诊断
 * @param startedAt 启动时间
 * @param finishedAt 结束时间，可空
 * @param cursorField 递增列名，全量时为空串
 * @param cursorValue 该运行成功提交的游标，无提交时为空串
 * @param audit 记录审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record LinkSyncRunDTO(String id, String typeId, long release, String status, boolean preview, String retryOf,
		int matched, int created, int ended, List<String> issues, Instant startedAt, Instant finishedAt,
		String cursorField, String cursorValue, RecordAuditDTO audit) {

	/** 首次运行不关联历史失败记录。 */
	public LinkSyncRunDTO(String id, String typeId, long release, String status, boolean preview, int matched,
			int created, int ended, List<String> issues, Instant startedAt, Instant finishedAt, String cursorField,
			String cursorValue, RecordAuditDTO audit) {
		this(id, typeId, release, status, preview, "", matched, created, ended, issues, startedAt, finishedAt,
				cursorField, cursorValue, audit);
	}
}
