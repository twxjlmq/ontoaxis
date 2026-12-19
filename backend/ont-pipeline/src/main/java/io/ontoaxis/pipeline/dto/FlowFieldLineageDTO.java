package io.ontoaxis.pipeline.dto;

import java.util.List;

/**
 * 固定输出字段的直接取值来源，排除条件和绑定值。
 *
 * @param field 部署时的输出列名
 * @param sources 原始表标识和原始字段名，按首次引用去重
 * @param nodes 沿依赖顺序排列的画布节点标识
 * @param complete 是否已确认所有分支的直接字段来源
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowFieldLineageDTO(String field, List<String> sources, List<String> nodes, boolean complete) {

	/**
	 * 复制本次追溯的来源与节点列表，防止调用方改写。
	 * @param field 部署时的输出列名
	 * @param sources 已核实的原始列，纯常量或无可确认来源时为空列表
	 * @param nodes 按依赖顺序排列的节点标识，无可确认路径时为空列表
	 * @param complete 是否已确认所有取值来源
	 */
	public FlowFieldLineageDTO {
		sources = List.copyOf(sources);
		nodes = List.copyOf(nodes);
	}

}
