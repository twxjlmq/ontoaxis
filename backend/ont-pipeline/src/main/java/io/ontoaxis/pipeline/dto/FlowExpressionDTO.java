package io.ontoaxis.pipeline.dto;

import java.util.List;

/**
 * 列、常量或带有序参数的函数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record FlowExpressionDTO(String op, String value, List<FlowExpressionDTO> args) {
}
