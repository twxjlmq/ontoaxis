package io.ontoaxis.pipeline.dto;

import java.time.Instant;
import java.util.List;

/**
 * 结构分析与有界试跑结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowPreviewDTO(List<FlowFieldDTO> fields, String sql, List<List<String>> rows, boolean truncated,
		Instant readAt, List<String> issues, List<FlowFieldDTO> beforeFields, List<List<String>> beforeRows, int hits) {
}
