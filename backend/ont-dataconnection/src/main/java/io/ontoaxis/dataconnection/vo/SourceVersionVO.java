package io.ontoaxis.dataconnection.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.SourceVersionDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 来源内容版本摘要。
 *
 * @param id 内容版本标识
 * @param number 内容版本号
 * @param contentType 媒体类型
 * @param size 原始字节数
 * @param recordCount 记录数量，在线文档为零
 * @param sha256 内容摘要
 * @param createdAt 版本生成时间
 * @param actor 操作人
 * @param restoredFrom 恢复自哪个版本，直接同步时为零
 * @param audit 创建及最近修改信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "来源内容版本摘要")
public record SourceVersionVO(@Schema(description = "内容版本标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "内容版本号", requiredMode = Schema.RequiredMode.REQUIRED) long number,
		@Schema(description = "媒体类型", requiredMode = Schema.RequiredMode.REQUIRED) String contentType,
		@Schema(description = "原始字节数", requiredMode = Schema.RequiredMode.REQUIRED) int size,
		@Schema(description = "记录数量，在线文档为零", requiredMode = Schema.RequiredMode.REQUIRED) int recordCount,
		@Schema(description = "内容摘要", requiredMode = Schema.RequiredMode.REQUIRED) String sha256,
		@Schema(description = "版本生成时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
		@Schema(description = "操作人", requiredMode = Schema.RequiredMode.REQUIRED) String actor,
		@Schema(description = "恢复自哪个版本，直接同步时为零", requiredMode = Schema.RequiredMode.REQUIRED) long restoredFrom,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {
	/**
	 * @param row 持久化摘要
	 * @return 展示内容，不含正文和连接信息
	 */
	public static SourceVersionVO fromDTO(SourceVersionDTO row) {
		return new SourceVersionVO(row.id(), row.number(), row.contentType(), row.size(), row.recordCount(),
				row.sha256(), row.createdAt(), row.actor(), row.restoredFrom(), row.audit());
	}
}
