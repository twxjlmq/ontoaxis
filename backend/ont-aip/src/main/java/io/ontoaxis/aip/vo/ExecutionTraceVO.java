package io.ontoaxis.aip.vo;

import java.util.List;
import io.ontoaxis.aip.dto.ExecutionTraceDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 一次调用链的授权时间线
 *
 * @param traceId 链路标识
 * @param spans 调用段
 * @param truncated 是否达到段数上限
 * @author 乌草坡
 * @since 0.1.0
 */
public record ExecutionTraceVO(
		@Schema(description = "链路标识", requiredMode = Schema.RequiredMode.REQUIRED) String traceId,
		@Schema(description = "调用段", requiredMode = Schema.RequiredMode.REQUIRED) List<ExecutionSpanVO> spans,
		@Schema(description = "是否达到段数上限", requiredMode = Schema.RequiredMode.REQUIRED) boolean truncated) {
	/**
	 * @param row 可见的运行数据
	 * @return 前端展示信息
	 */
	public static ExecutionTraceVO from(ExecutionTraceDTO row) {
		return new ExecutionTraceVO(row.traceId(), row.spans().stream().map(ExecutionSpanVO::from).toList(),
				row.truncated());
	}
}
