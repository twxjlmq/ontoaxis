package io.ontoaxis.pipeline.dto;

import java.util.List;

/**
 * 部署后的可执行定义。参数按 SQL 中的占位符顺序绑定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record PipelinePlanDTO(String flowId, long release, String name, List<FlowFieldDTO> fields, String sql,
		List<String> parameters, List<FlowInputDTO> inputs, String outputId) {
	public PipelinePlanDTO {
		java.util.Objects.requireNonNull(outputId, "outputId");
		fields = List.copyOf(fields);
		parameters = List.copyOf(parameters);
		inputs = List.copyOf(inputs);
	}
}
