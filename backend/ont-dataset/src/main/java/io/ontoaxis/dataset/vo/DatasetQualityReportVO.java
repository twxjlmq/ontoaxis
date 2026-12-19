package io.ontoaxis.dataset.vo;

import java.time.Instant;

import io.ontoaxis.dataset.dto.DatasetQualityReportDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 数据集检查报告。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "数据集检查报告")
public record DatasetQualityReportVO(
		@Schema(description = "读取标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "发布版本", requiredMode = Schema.RequiredMode.REQUIRED) long revision,
		@Schema(description = "开始读取时的规则版本", requiredMode = Schema.RequiredMode.REQUIRED) long ruleVersion,
		@Schema(description = "已交付行数", requiredMode = Schema.RequiredMode.REQUIRED) int rowCount,
		@Schema(description = "检查结论", allowableValues = {
				"PASSED", "WARNING", "FAILED" }, requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "检查说明", requiredMode = Schema.RequiredMode.REQUIRED) String reason,
		@Schema(description = "读取开始时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant startedAt){
	/** 生成可展示的检查结果。 */
	static DatasetQualityReportVO from(DatasetQualityReportDTO item) {
		return new DatasetQualityReportVO(item.id(), item.revision(), item.ruleVersion(), item.rowCount(),
				item.status(), item.reason(), item.startedAt());
	}
}
