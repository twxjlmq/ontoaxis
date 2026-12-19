package io.ontoaxis.aip.dto;

import java.time.Instant;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按主体及目标访问范围分页后的套件摘要。
 *
 * @param id 套件标识
 * @param name 套件名称
 * @param version 修订号
 * @param targetCount 目标数
 * @param caseCount 用例数
 * @param metricCount 指标数
 * @param updatedAt 最近更新时间
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSuiteSummaryDTO(@Schema(description = "套件标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "套件名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "修订号", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "目标数", requiredMode = Schema.RequiredMode.REQUIRED) int targetCount,
		@Schema(description = "用例数", requiredMode = Schema.RequiredMode.REQUIRED) int caseCount,
		@Schema(description = "指标数", requiredMode = Schema.RequiredMode.REQUIRED) int metricCount,
		@Schema(description = "最近更新时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(description = "审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

}
