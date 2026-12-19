package io.ontoaxis.dataset.dto;

/**
 * 按发布版本固定的行数检查规则，规则版本零表示尚未配置。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetQualityRuleDTO(long revision, long version, int minimumRows, int maximumRows, int changePercent) {
}
