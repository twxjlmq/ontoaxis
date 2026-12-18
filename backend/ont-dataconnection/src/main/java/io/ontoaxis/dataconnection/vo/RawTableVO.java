package io.ontoaxis.dataconnection.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.RawTableDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 原始表登记摘要。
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
@Schema(description = "原始表登记摘要")
public record RawTableVO(@Schema(description = "登记标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "库或模式", requiredMode = Schema.RequiredMode.REQUIRED) String schemaName,
		@Schema(description = "表名", requiredMode = Schema.RequiredMode.REQUIRED) String tableName,
		@Schema(description = "字段数", requiredMode = Schema.RequiredMode.REQUIRED) int fieldCount,
		@Schema(description = "最近同步时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant syncedAt,
		@Schema(description = "登记版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "结构指纹，按字段顺序计算的 SHA-256", pattern = "^[0-9a-f]{64}$",
				requiredMode = Schema.RequiredMode.REQUIRED) String fingerprint,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {

	/**
	 * @param row 登记摘要
	 * @return 仅包含列表需要的展示信息
	 */
	public static RawTableVO fromDTO(RawTableDTO row) {
		return new RawTableVO(row.id(), row.schemaName(), row.tableName(), row.fieldCount(), row.syncedAt(),
				row.version(), row.fingerprint(), row.audit());
	}
}
