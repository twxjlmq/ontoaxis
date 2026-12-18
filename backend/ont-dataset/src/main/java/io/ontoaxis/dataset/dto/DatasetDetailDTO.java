package io.ontoaxis.dataset.dto;

import java.util.List;

/**
 * 所选版本与当前目录，历史定义只读。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetDetailDTO(DatasetSummaryDTO summary, long revision, DatasetDefinitionDTO definition,
		List<DatasetVersionDTO> versions) {
}
