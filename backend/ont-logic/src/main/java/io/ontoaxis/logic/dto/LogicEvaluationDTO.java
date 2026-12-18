package io.ontoaxis.logic.dto;

import java.util.List;

/**
 * 本次求值结果和可选调试信息。
 *
 * @param value 最终规范文本
 * @param steps 试算返回的步骤列表，正式调用为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicEvaluationDTO(String value, List<LogicStepDTO> steps) {
}
