package io.ontoaxis.aip.vo;

import java.time.Instant;
import io.ontoaxis.aip.dto.ExecutionErrorDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按服务与错误码聚合
 *
 * @param kind 服务
 * @param code 错误码
 * @param count 发生次数
 * @param lastAt 最近时间
 * @param traceId 最近的关联链路
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionErrorVO(@Schema(description = "服务", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "错误码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "发生次数", requiredMode = Schema.RequiredMode.REQUIRED) long count,
		@Schema(description = "最近时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant lastAt,
		@Schema(description = "最近的关联链路", requiredMode = Schema.RequiredMode.REQUIRED) String traceId) {
	/**
	 * @param row 可见的运行数据
	 * @return 前端展示信息
	 */
	public static ExecutionErrorVO from(ExecutionErrorDTO row) {
		return new ExecutionErrorVO(row.kind(), row.code(), row.count(), row.lastAt(), row.traceId());
	}
}
