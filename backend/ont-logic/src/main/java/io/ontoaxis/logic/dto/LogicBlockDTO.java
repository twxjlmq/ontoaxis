package io.ontoaxis.logic.dto;

import java.util.List;

/**
 * 计算块。
 *
 * @param name 计算结果名称
 * @param operator 运算类型
 * @param arguments 有序参数
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicBlockDTO(String name, String operator, List<LogicArgumentDTO> arguments) {

}
