package io.ontoaxis.aip.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;
import java.util.List;

/**
 * 助手运行摘要。
 *
 * @param requestId 请求标识
 * @param release 发布版本，试聊为零
 * @param status 运行状态 RUNNING、SUCCEEDED 或 FAILED
 * @param elapsedMs 耗时毫秒
 * @param steps 步骤摘要，不含输入或结果
 * @param helpful 本人反馈，未提交时为空
 * @param audit 发起与最近修改记录
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentRunSummaryDTO(String requestId, long release, String status, long elapsedMs,
		List<AgentStepDTO> steps, Boolean helpful, RecordAuditDTO audit) {

}
