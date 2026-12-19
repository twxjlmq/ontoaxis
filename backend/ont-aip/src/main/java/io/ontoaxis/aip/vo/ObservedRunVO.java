package io.ontoaxis.aip.vo;

import java.time.Instant;

import io.ontoaxis.aip.dto.ObservedRunDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 单次执行的受控诊断摘要。
 *
 * @param kind 资源类型
 * @param resourceId 资源标识
 * @param name 资源名称
 * @param release 运行发布版本，零为试跑
 * @param requestId 请求标识
 * @param startedAt 开始时间
 * @param status 执行状态
 * @param elapsedMs 耗时毫秒
 * @param errorCode 受控错误码
 * @param calls 本次直接模型请求数
 * @param reported 完整上报用量的请求数
 * @param tokens 已报告输入和输出总量
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObservedRunVO(@Schema(description = "资源类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "资源标识", requiredMode = Schema.RequiredMode.REQUIRED) String resourceId,
		@Schema(description = "资源名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "运行发布版本，零为试跑", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Schema(description = "开始时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant startedAt,
		@Schema(description = "执行状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "耗时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "受控错误码", requiredMode = Schema.RequiredMode.REQUIRED) String errorCode,
		@Schema(description = "本次直接模型请求数", requiredMode = Schema.RequiredMode.REQUIRED) long calls,
		@Schema(description = "完整上报用量的请求数", requiredMode = Schema.RequiredMode.REQUIRED) long reported,
		@Schema(description = "已报告输入和输出总量", requiredMode = Schema.RequiredMode.REQUIRED) long tokens) {
	/**
	 * @param source 授权范围内的运行统计
	 * @return 页面可见摘要
	 */
	public static ObservedRunVO from(ObservedRunDTO source) {
		return new ObservedRunVO(source.kind(), source.resourceId(), source.name(), source.release(),
				source.requestId(), source.startedAt(), source.status(), source.elapsedMs(), source.errorCode(),
				source.calls(), source.reported(), source.tokens());
	}

}
