package io.ontoaxis.object.dto;

import java.time.Instant;
import java.util.List;

/**
 * 映射试跑结果，样例行不落盘。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectMappingPreviewDTO(List<String> fields, List<List<String>> rows, List<String> issues,
		boolean truncated, Instant readAt, String schema) {
}
