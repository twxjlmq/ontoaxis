package io.ontoaxis.aip.dto;

import java.time.Instant;

/**
 * 本人正式对话元数据。
 *
 * @param sessionId 本人同版本的对话标识
 * @param release 固定正式版本
 * @param runs 调用次数
 * @param retained 保留正文的轮次数
 * @param lastTime 最近一次提问时间
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentSessionDTO(String sessionId, long release, long runs, long retained, Instant lastTime) {
	@Override
	public String toString() {
		return "AgentSessionDTO[redacted]";
	}
}
