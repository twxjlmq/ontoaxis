package io.ontoaxis.dataconnection.dto;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 在线文档同步结果，仅含受控信息和内容摘要。
 *
 * @param id 同步记录标识
 * @param sourceVersion 同步时的来源版本
 * @param scheduled 是否定时同步
 * @param success 是否成功
 * @param changed 是否更新快照
 * @param contentType 媒体类型，失败时为空串
 * @param size 原始字节数，失败时为零
 * @param sha256 内容摘要，失败时为空串
 * @param message 受控结果说明
 * @param actor 触发人
 * @param elapsedMs 耗时毫秒
 * @param syncedAt 记录时间
 * @param audit 创建及最近修改信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record OnlineDocumentRecordDTO(String id, long sourceVersion, boolean scheduled, boolean success,
		boolean changed, String contentType, int size, String sha256, String message, String actor, long elapsedMs,
		Instant syncedAt, RecordAuditDTO audit) {
}
