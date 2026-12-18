package io.ontoaxis.dataconnection.vo;

import java.time.Instant;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.RawTableDTO;
import io.ontoaxis.dataconnection.dto.RawTableSummaryDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 原始表管理列表的结构摘要与所属数据源。
 *
 * @param id 原始表登记标识
 * @param schemaName 库或模式
 * @param tableName 表名
 * @param fieldCount 字段数
 * @param syncedAt 上次成功同步时间
 * @param version 结构版本
 * @param fingerprint 有序字段名和类型的 SHA-256 摘要
 * @param sourceId 所属数据源标识
 * @param sourceName 数据源名称
 * @param sourceEnabled 来源是否启用
 * @param sourceVersion 来源配置版本
 * @param connector 连接器，旧目录已移除时为空字符串
 * @param audit 创建及最近修改信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "原始表及所属数据源摘要")
public record RawTableSummaryVO(@Schema(description = "登记标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "库或模式", requiredMode = Schema.RequiredMode.REQUIRED) String schemaName,
		@Schema(description = "表名", requiredMode = Schema.RequiredMode.REQUIRED) String tableName,
		@Schema(description = "字段数", requiredMode = Schema.RequiredMode.REQUIRED) int fieldCount,
		@Schema(description = "最近同步时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant syncedAt,
		@Schema(description = "登记版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "结构指纹，按字段顺序计算的 SHA-256", pattern = "^[0-9a-f]{64}$",
				requiredMode = Schema.RequiredMode.REQUIRED) String fingerprint,
		@Schema(description = "数据源标识", requiredMode = Schema.RequiredMode.REQUIRED) String sourceId,
		@Schema(description = "数据源名称", requiredMode = Schema.RequiredMode.REQUIRED) String sourceName,
		@Schema(description = "数据源是否启用", requiredMode = Schema.RequiredMode.REQUIRED) boolean sourceEnabled,
		@Schema(description = "数据源版本", requiredMode = Schema.RequiredMode.REQUIRED) long sourceVersion,
		@Schema(description = "连接器，旧目录已移除时为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String connector,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {

	/**
	 * 平铺表结构摘要与来源字段，不公开内部目录名。
	 * @param summary 原始表管理摘要
	 * @return 列表行
	 */
	public static RawTableSummaryVO fromDTO(RawTableSummaryDTO summary) {
		RawTableDTO row = summary.table();
		return new RawTableSummaryVO(row.id(), row.schemaName(), row.tableName(), row.fieldCount(), row.syncedAt(),
				row.version(), row.fingerprint(), summary.sourceId(), summary.sourceName(), summary.sourceEnabled(),
				summary.sourceVersion(), summary.connector(), row.audit());
	}
}
