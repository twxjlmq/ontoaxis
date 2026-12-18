package io.ontoaxis.logic.dto;

import java.util.List;

/**
 * 函数定义。
 *
 * @param code 函数 API 名称
 * @param name 显示名称
 * @param description 函数说明
 * @param inputs 输入参数
 * @param blocks 有序计算块
 * @param outputType 返回类型
 * @param tests 测试用例
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicDefinitionDTO(String code, String name, String description, List<LogicInputDTO> inputs,
		List<LogicBlockDTO> blocks, String outputType, List<LogicTestDTO> tests) {

}
