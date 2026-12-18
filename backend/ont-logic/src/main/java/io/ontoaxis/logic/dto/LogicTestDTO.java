package io.ontoaxis.logic.dto;

import java.util.Map;

/**
 * 函数测试用例。
 *
 * @param name 用例名称
 * @param inputs 输入名称和测试值
 * @param expected 期望结果
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicTestDTO(String name, Map<String, String> inputs, String expected) {

}
