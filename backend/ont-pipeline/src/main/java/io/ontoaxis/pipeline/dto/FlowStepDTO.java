package io.ontoaxis.pipeline.dto;

import java.util.List;

/**
 * 转换路径中的单个操作。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowStepDTO(String kind, String target, FlowExpressionDTO expression, List<String> fields,
		String operator, String field) {
}
