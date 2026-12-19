package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AiLogicRunSummaryDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * AI 函数运行摘要。
 *
 * @param requestId 请求标识
 * @param release 发布版本，零表示试跑
 * @param status 运行状态 RUNNING、SUCCEEDED 或 FAILED
 * @param elapsedMs 运行耗时毫秒
 * @param errorCode 失败码，非失败时为空字符串
 * @param audit 发起与最近修改记录
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "AI 函数运行摘要")
public record AiLogicRunSummaryVO(
		@Schema(description = "请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Schema(description = "发布版本，零表示试跑", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "运行状态 RUNNING、SUCCEEDED 或 FAILED",
				requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "运行耗时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "失败码，非失败时为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String errorCode,
		@Schema(description = "发起与最近修改记录", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param item 运行摘要
	 * @return 已授权的历史记录
	 */
	public static AiLogicRunSummaryVO from(AiLogicRunSummaryDTO item) {
		return new AiLogicRunSummaryVO(item.requestId(), item.release(), item.status(), item.elapsedMs(),
				item.errorCode(), item.audit());
	}
}
