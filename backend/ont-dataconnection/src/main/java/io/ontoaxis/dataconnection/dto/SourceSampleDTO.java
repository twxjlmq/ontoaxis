package io.ontoaxis.dataconnection.dto;

import java.util.List;

/**
 * 来源当前的有限样例，不写入原始表。
 *
 * @param columns 按源库顺序排列的列名
 * @param rows 用于展示的限长值
 * @param nullCounts 与列顺序一致的真实空值数量
 * @param keyCandidates 样例中可作为单列键的候选列名，不代表源库约束
 * @author 乌草坡
 * @since 0.1.0
 */
public record SourceSampleDTO(List<String> columns, List<List<String>> rows, List<Integer> nullCounts,
		List<String> keyCandidates) {
}
