package io.ontoaxis.logic.dto;

/**
 * 单个函数块的调试信息。
 *
 * @param name 块名称
 * @param type 推导出的结果类型
 * @param value 步骤结果
 * @param elapsedUs 计算耗时，微秒
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicStepDTO(String name, String type, String value, long elapsedUs) {
}
