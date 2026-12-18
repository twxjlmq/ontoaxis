package io.ontoaxis.dataconnection.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.SourceSyncPlanDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 远程来源定时同步设置。
 *
 * @param available 服务端调度开关
 * @param enabled 是否启用定时同步
 * @param intervalMinutes 同步间隔分钟数
 * @param nextRun 下次执行时间，未设置为空串
 * @param lastRun 最近触发时间，未执行为空串
 * @param outcome 最近结果或暂停原因
 * @param version 计划版本
 * @param audit 创建及最近修改信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "远程来源定时同步设置")
public record SourceSyncPlanVO(
		@Schema(description = "服务端是否启用调度", requiredMode = Schema.RequiredMode.REQUIRED) boolean available,
		@Schema(description = "是否定时执行", requiredMode = Schema.RequiredMode.REQUIRED) boolean enabled,
		@Schema(description = "间隔分钟", requiredMode = Schema.RequiredMode.REQUIRED) int intervalMinutes,
		@Schema(description = "下次执行时间，未启用为空", requiredMode = Schema.RequiredMode.REQUIRED) String nextRun,
		@Schema(description = "最近执行时间，未执行为空", requiredMode = Schema.RequiredMode.REQUIRED) String lastRun,
		@Schema(description = "最近执行结果或暂停原因", requiredMode = Schema.RequiredMode.REQUIRED) String outcome,
		@Schema(description = "计划版本，尚未设置为零", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {
	/**
	 * 不暴露调度使用的身份签发方和来源绑定。
	 * @param row 当前计划摘要
	 * @return 用于展示的计划
	 */
	public static SourceSyncPlanVO fromDTO(SourceSyncPlanDTO row) {
		return new SourceSyncPlanVO(row.available(), row.enabled(), row.intervalMinutes(), row.nextRun(), row.lastRun(),
				row.outcome(), row.version(), row.audit());
	}
}
