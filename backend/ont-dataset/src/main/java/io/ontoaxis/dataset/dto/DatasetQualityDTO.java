package io.ontoaxis.dataset.dto;

import java.util.List;

/**
 * 一个数据集发布版本使用的规则及最近检查结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetQualityDTO(DatasetQualityRuleDTO rule, List<DatasetQualityReportDTO> reports) {
}
