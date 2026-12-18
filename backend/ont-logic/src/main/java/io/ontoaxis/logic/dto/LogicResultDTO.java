package io.ontoaxis.logic.dto;

import java.util.List;

/**
 * 函数执行结果。
 *
 * @param run 运行摘要
 * @param value 输出值或空串
 * @param steps 试算步骤
 * @param assertions 测试断言
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicResultDTO(LogicRunDTO run, String value, List<LogicStepDTO> steps,
		List<LogicAssertionDTO> assertions) {

}
