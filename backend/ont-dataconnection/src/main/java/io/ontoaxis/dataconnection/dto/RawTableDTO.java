package io.ontoaxis.dataconnection.dto;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 原始表列表投影，不读取字段正文。
 *
 * @param id 原始表登记标识
 * @param schemaName 库或模式
 * @param tableName 表名
 * @param fieldCount 字段数量
 * @param syncedAt 最近同步时间
 * @param version 登记版本
 * @param fingerprint 有序字段名和类型的 SHA-256 摘要
 * @param audit 创建及最近修改信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record RawTableDTO(String id, String schemaName, String tableName, int fieldCount, Instant syncedAt,
		long version, String fingerprint, RecordAuditDTO audit) {
}
