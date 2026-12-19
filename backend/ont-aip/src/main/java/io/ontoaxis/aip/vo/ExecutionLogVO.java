package io.ontoaxis.aip.vo;

import java.time.Instant;
import io.ontoaxis.aip.dto.ExecutionLogDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 服务执行日志事件
 *
 * @param traceId 链路标识
 * @param span 所属执行段
 * @param at 事件时间
 * @param level 日志级别
 * @param event 事件类型
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionLogVO(@Schema(description = "链路标识", requiredMode = Schema.RequiredMode.REQUIRED) String traceId,
		@Schema(description = "所属执行段", requiredMode = Schema.RequiredMode.REQUIRED) ExecutionSpanVO span,
		@Schema(description = "事件时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant at,
		@Schema(description = "日志级别", requiredMode = Schema.RequiredMode.REQUIRED) String level,
		@Schema(description = "事件类型", requiredMode = Schema.RequiredMode.REQUIRED) String event) {
	/**
	 * @param row 可见的运行数据
	 * @return 前端展示信息
	 */
	public static ExecutionLogVO from(ExecutionLogDTO row) {
		return new ExecutionLogVO(row.traceId(), ExecutionSpanVO.from(row.span()), row.at(), row.level(), row.event());
	}
}
