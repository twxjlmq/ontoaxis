package io.ontoaxis.aip.dto;

import java.time.Instant;

/**
 * 助手正式会话的单轮记录。
 *
 * @param requestId 请求标识
 * @param status 运行状态 RUNNING、SUCCEEDED 或 FAILED
 * @param retained 是否保留本轮问答
 * @param question 用户问题，未保留时为空串
 * @param answer 助手答复，未保留时为空串
 * @param helpful 本轮评价，未评价时为空
 * @param createdAt 请求提交时间
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentSessionTurnDTO(String requestId, String status, boolean retained, String question, String answer,
		Boolean helpful, Instant createdAt) {
	@Override
	public String toString() {
		return "AgentSessionTurnDTO[redacted]";
	}
}
