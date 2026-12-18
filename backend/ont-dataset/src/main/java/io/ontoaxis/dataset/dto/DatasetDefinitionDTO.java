package io.ontoaxis.dataset.dto;

import java.util.List;

import io.ontoaxis.pipeline.dto.PipelinePlanDTO;

/**
 * 版本快照，包含业务口径和可重新校验的编译结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetDefinitionDTO(String name, String category, String grain, String description, PipelinePlanDTO plan,
		List<DatasetFieldDTO> fields) {
}
