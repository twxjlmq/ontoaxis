package io.ontoaxis.dataconnection.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.OnlineDocumentRecordDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 在线文档同步摘要。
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
@Schema(description = "在线文档同步摘要")
public record OnlineDocumentRecordVO(
		@Schema(description = "同步记录标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "来源配置版本", requiredMode = Schema.RequiredMode.REQUIRED) long sourceVersion,
		@Schema(description = "是否定时同步", requiredMode = Schema.RequiredMode.REQUIRED) boolean scheduled,
		@Schema(description = "是否成功", requiredMode = Schema.RequiredMode.REQUIRED) boolean success,
		@Schema(description = "是否更新快照", requiredMode = Schema.RequiredMode.REQUIRED) boolean changed,
		@Schema(description = "媒体类型，失败时为空", requiredMode = Schema.RequiredMode.REQUIRED) String contentType,
		@Schema(description = "原始字节数", requiredMode = Schema.RequiredMode.REQUIRED) int size,
		@Schema(description = "内容 SHA-256，失败时为空", requiredMode = Schema.RequiredMode.REQUIRED) String sha256,
		@Schema(description = "受控结果说明", requiredMode = Schema.RequiredMode.REQUIRED) String message,
		@Schema(description = "发起人", requiredMode = Schema.RequiredMode.REQUIRED) String actor,
		@Schema(description = "用时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "记录时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant syncedAt,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {
	/**
	 * 转换为接口结果。
	 * @param row 服务层结果
	 * @return 在线文档同步摘要
	 */
	public static OnlineDocumentRecordVO fromDTO(OnlineDocumentRecordDTO row) {
		return new OnlineDocumentRecordVO(row.id(), row.sourceVersion(), row.scheduled(), row.success(), row.changed(),
				row.contentType(), row.size(), row.sha256(), row.message(), row.actor(), row.elapsedMs(),
				row.syncedAt(), row.audit());
	}
}
