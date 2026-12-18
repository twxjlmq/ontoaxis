package io.ontoaxis.logic.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.logic.dto.LogicRunDTO;

/**
 * 函数运行摘要。
 *
 * @param id 运行标识
 * @param functionId 函数标识
 * @param version 草稿基线版本
 * @param release 发布版本，试算和测试为零
 * @param mode 执行方式
 * @param caller 可信调用入口
 * @param status 执行状态
 * @param message 结果摘要
 * @param elapsedUs 执行耗时（微秒）
 * @param audit 执行人和时间
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "函数运行摘要")
public record LogicRunVO(@Schema(description = "运行标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "函数标识", requiredMode = Schema.RequiredMode.REQUIRED) String functionId,
		@Schema(description = "草稿基线版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "发布版本，试算和测试为零", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "执行方式", requiredMode = Schema.RequiredMode.REQUIRED) String mode,
		@Schema(description = "可信调用入口", requiredMode = Schema.RequiredMode.REQUIRED) String caller,
		@Schema(description = "执行状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "结果摘要", requiredMode = Schema.RequiredMode.REQUIRED) String message,
		@Schema(description = "执行耗时（微秒）", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedUs,
		@Schema(description = "执行人和时间", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {
	/**
	 * @param item 执行服务返回的结果
	 * @return 对外响应
	 */
	public static LogicRunVO from(LogicRunDTO item) {
		return new LogicRunVO(item.id(), item.functionId(), item.version(), item.release(), item.mode(), item.caller(),
				item.status(), item.message(), item.elapsedUs(), item.audit());
	}
}
