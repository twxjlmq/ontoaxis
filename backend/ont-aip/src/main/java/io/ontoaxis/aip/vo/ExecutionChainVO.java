package io.ontoaxis.aip.vo;

import java.time.Instant;
import io.ontoaxis.aip.dto.ExecutionChainDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按可见执行段汇总的一次调用链
 *
 * @param traceId 链路标识
 * @param startedAt 开始时间
 * @param elapsedMs 起止间隔毫秒
 * @param status 执行状态
 * @param spanCount 执行段数
 * @param failures 失败段数
 * @param root 首个可见调用
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionChainVO(
		@Schema(description = "链路标识", requiredMode = Schema.RequiredMode.REQUIRED) String traceId,
		@Schema(description = "开始时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant startedAt,
		@Schema(description = "起止间隔毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "执行状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "执行段数", requiredMode = Schema.RequiredMode.REQUIRED) int spanCount,
		@Schema(description = "失败段数", requiredMode = Schema.RequiredMode.REQUIRED) int failures,
		@Schema(description = "首个可见调用", requiredMode = Schema.RequiredMode.REQUIRED) ExecutionSpanVO root) {
	/**
	 * @param row 可见的运行数据
	 * @return 前端展示信息
	 */
	public static ExecutionChainVO from(ExecutionChainDTO row) {
		return new ExecutionChainVO(row.traceId(), row.startedAt(), row.elapsedMs(), row.status(), row.spanCount(),
				row.failures(), ExecutionSpanVO.from(row.root()));
	}
}
