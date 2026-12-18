package io.ontoaxis.dataconnection.dto;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 无需读取正文的版本摘要。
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
public record SourceVersionDTO(String id, long number, String contentType, int size, int recordCount, String sha256,
		Instant createdAt, String actor, long restoredFrom, RecordAuditDTO audit) {
}
