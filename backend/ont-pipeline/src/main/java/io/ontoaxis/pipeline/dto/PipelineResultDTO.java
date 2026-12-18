package io.ontoaxis.pipeline.dto;

import java.util.List;

/**
 * 保留空值的按需读取结果。截断结果不可用于推断完整性。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record PipelineResultDTO(List<List<String>> rows, boolean truncated, List<String> issues) {
}
