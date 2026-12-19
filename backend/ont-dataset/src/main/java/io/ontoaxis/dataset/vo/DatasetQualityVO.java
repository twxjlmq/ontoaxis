package io.ontoaxis.dataset.vo;

import java.util.List;
import io.ontoaxis.dataset.dto.DatasetQualityDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 当前规则和最近检查历史。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "数据集质量检查")
public record DatasetQualityVO(
		@Schema(description = "当前规则", requiredMode = Schema.RequiredMode.REQUIRED) DatasetQualityRuleVO rule,
		@Schema(description = "最近五十条检查结果",
				requiredMode = Schema.RequiredMode.REQUIRED) List<DatasetQualityReportVO> reports) {
	/** 仅返回当前发布版本的检查结果。 */
	public static DatasetQualityVO from(DatasetQualityDTO quality) {
		return new DatasetQualityVO(DatasetQualityRuleVO.from(quality.rule()),
				quality.reports().stream().map(DatasetQualityReportVO::from).toList());
	}
}
