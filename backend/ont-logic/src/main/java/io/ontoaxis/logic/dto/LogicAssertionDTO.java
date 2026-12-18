package io.ontoaxis.logic.dto;

/**
 * 单条样例的断言结果。
 *
 * @param name 样例名称
 * @param passed 是否与预期一致
 * @param actual 实际结果，计算失败为空串
 * @param message 断言结论或安全的异常信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicAssertionDTO(String name, boolean passed, String actual, String message) {
}
