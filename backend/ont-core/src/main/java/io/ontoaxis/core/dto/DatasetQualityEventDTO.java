package io.ontoaxis.core.dto;

/**
 * 数据集质量异常的可回放摘要，按当前清单独立编号。
 *
 * @param position 质量异常位置
 * @param runId 批次读取标识
 * @param revision 固定的数据集修订
 * @param status 异常状态
 * @param rowCount 实际读取行数
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetQualityEventDTO(long position, String runId, long revision, String status, long rowCount) {
}
