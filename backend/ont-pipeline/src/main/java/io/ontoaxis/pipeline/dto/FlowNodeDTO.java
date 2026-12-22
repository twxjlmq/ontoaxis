package io.ontoaxis.pipeline.dto;

import java.util.List;

/**
 * 清洗图节点，输入顺序决定左右表。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowNodeDTO(String id, String kind, double x, double y, List<String> inputs, String sourceId,
		String tableId, String tableLabel, List<String> fields, String field, String target, String operator,
		String value, String other, List<String> keys, List<FlowMappingDTO> mapping, String label,
		List<FlowStepDTO> steps, List<String> rightFields, List<FlowParameterDTO> parameters, FlowLlmDTO llm) {
	/**
	 * @param resolved 已展开的步骤
	 * @return 编译使用的节点副本，原图保留参数和复用关系
	 */
	public FlowNodeDTO withSteps(List<FlowStepDTO> resolved) {
		return new FlowNodeDTO(id, kind, x, y, inputs, sourceId, tableId, tableLabel, fields, field, target, operator,
				value, other, keys, mapping, label, resolved, rightFields, parameters, llm);
	}
}
