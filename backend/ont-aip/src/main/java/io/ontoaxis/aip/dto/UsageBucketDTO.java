package io.ontoaxis.aip.dto;

/**
 * 按 UTC 统计执行耗时与模型用量。
 *
 * @param bucket UTC日期，全部时为ALL
 * @param executions 执行次数
 * @param failures 失败次数
 * @param p95Ms 已结束执行的P95耗时毫秒，负数表示无样本
 * @param calls 直接模型请求数
 * @param reported 完整上报用量次数
 * @param tokens 已报告的Token总量
 * @author 乌草坡
 * @since 0.1.0
 */
public record UsageBucketDTO(String bucket, long executions, long failures, long p95Ms, long calls, long reported,
		long tokens) {
}
