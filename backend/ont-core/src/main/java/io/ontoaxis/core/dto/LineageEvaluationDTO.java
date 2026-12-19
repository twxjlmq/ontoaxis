package io.ontoaxis.core.dto;

/**
 * 评估集本次修订的最后一次完整运行。无结果时保留用例总数，不虚构通过率。
 *
 * @param runId 运行标识，尚无完整运行时留空
 * @param release 本次评估的目标发布版本，无运行时为绑定版本
 * @param passed 所有迭代均通过的用例数
 * @param total 评估集用例数
 * @author 乌草坡
 * @since 0.1.0
 */
public record LineageEvaluationDTO(String runId, long release, int passed, int total) {
}
