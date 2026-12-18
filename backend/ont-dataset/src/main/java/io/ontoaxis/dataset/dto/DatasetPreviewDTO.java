package io.ontoaxis.dataset.dto;

import java.time.Instant;
import java.util.List;

/**
 * 本次有界读取结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetPreviewDTO(String id, Instant startedAt, List<List<String>> rows, boolean truncated,
		List<Integer> nullCounts, List<Integer> distinctCounts, List<String> issues) {
}
