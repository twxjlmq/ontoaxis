package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.UsageBucketDTO;
import io.swagger.v3.oas.annotations.media.Schema;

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
public record UsageBucketVO(
		@Schema(description = "UTC日期，全部时为ALL", requiredMode = Schema.RequiredMode.REQUIRED) String bucket,
		@Schema(description = "执行次数", requiredMode = Schema.RequiredMode.REQUIRED) long executions,
		@Schema(description = "失败次数", requiredMode = Schema.RequiredMode.REQUIRED) long failures,
		@Schema(description = "已结束执行的P95耗时毫秒，负数表示无样本", requiredMode = Schema.RequiredMode.REQUIRED) long p95Ms,
		@Schema(description = "直接模型请求数", requiredMode = Schema.RequiredMode.REQUIRED) long calls,
		@Schema(description = "完整上报用量次数", requiredMode = Schema.RequiredMode.REQUIRED) long reported,
		@Schema(description = "已报告的Token总量", requiredMode = Schema.RequiredMode.REQUIRED) long tokens) {
	/**
	 * @param source 授权范围内的运行统计
	 * @return 页面可见摘要
	 */
	public static UsageBucketVO from(UsageBucketDTO source) {
		return new UsageBucketVO(source.bucket(), source.executions(), source.failures(), source.p95Ms(),
				source.calls(), source.reported(), source.tokens());
	}

}
