package io.ontoaxis.dataset.dto;

import java.util.List;

/**
 * 一次批量读取的最终结论。接收方在取得完整且通过门禁的结论前不得提交暂存数据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetReadDTO(String id, int rowCount, boolean complete, List<String> issues) {
}
