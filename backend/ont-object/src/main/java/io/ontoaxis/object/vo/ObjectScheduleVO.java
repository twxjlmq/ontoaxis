package io.ontoaxis.object.vo;

import java.time.Instant;
import io.ontoaxis.object.dto.ObjectScheduleDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象定时同步设置。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象定时同步设置")
public record ObjectScheduleVO(
		@Schema(description = "计划并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "固定对象类型版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "执行间隔分钟数，零表示关闭", requiredMode = Schema.RequiredMode.REQUIRED) int intervalMinutes,
		@Schema(description = "下次执行时间，可空", nullable = true) Instant nextRun,
		@Schema(description = "最近执行结果", requiredMode = Schema.RequiredMode.REQUIRED) String lastResult) {

	/**
	 * 转换为对外视图。
	 * @param value 服务返回的业务数据
	 * @return 对外展示的视图
	 */
	public static ObjectScheduleVO from(ObjectScheduleDTO value) {
		return new ObjectScheduleVO(value.version(), value.release(), value.intervalMinutes(), value.nextRun(),
				value.lastResult());
	}

}
