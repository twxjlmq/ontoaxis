package io.ontoaxis.aip.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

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
public record AiLogicRunSummaryDTO(String requestId, long release, String status, long elapsedMs, String errorCode,
		RecordAuditDTO audit) {
}
