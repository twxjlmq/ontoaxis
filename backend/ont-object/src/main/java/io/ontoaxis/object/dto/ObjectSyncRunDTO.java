package io.ontoaxis.object.dto;

import java.time.Instant;
import java.util.List;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 固定类型与数据集版本的一次对象同步或差异预览。
 *
 * @param id 运行幂等标识
 * @param readId 预分配的数据集读取标识，取数前失败时可能没有对应读取记录
 * @param typeId 对象类型
 * @param release 固定类型和映射版本
 * @param datasetId 逻辑数据集
 * @param revision 固定数据集版本
 * @param preview 是否只展示差异
 * @param retryOf 原失败或取消标识，首次为空串
 * @param status 运行状态
 * @param startedAt 领取时间
 * @param finishedAt 结束时间，运行中为空
 * @param created 新增数
 * @param updated 变化与恢复数
 * @param unchanged 无变化的来源行数
 * @param missing 新标记待删除的实例数
 * @param cursorField 单调递增的整数列，全量时为空串
 * @param cursorValue 正式成功提交的游标值，无进度时为空串
 * @param issues 安全提示，最多二十条
 * @param audit 发起与完成审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSyncRunDTO(String id, String readId, String typeId, long release, String datasetId, long revision,
		boolean preview, String retryOf, String status, Instant startedAt, Instant finishedAt, int created, int updated,
		int unchanged, int missing, String cursorField, String cursorValue, List<String> issues, RecordAuditDTO audit) {
}
