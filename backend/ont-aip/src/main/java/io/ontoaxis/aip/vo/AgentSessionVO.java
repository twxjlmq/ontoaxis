package io.ontoaxis.aip.vo;

import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.aip.dto.AgentSessionDTO;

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
@Schema(description = "本人正式对话元数据")
public record AgentSessionVO(
		@Schema(description = "本人同版本的对话标识", requiredMode = Schema.RequiredMode.REQUIRED) String sessionId,
		@Schema(description = "固定正式版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "调用次数", requiredMode = Schema.RequiredMode.REQUIRED) long runs,
		@Schema(description = "保留正文的轮次数", requiredMode = Schema.RequiredMode.REQUIRED) long retained,
		@Schema(description = "最近一次提问时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant lastTime) {
	/**
	 * @param item 经过授权的记录
	 * @return 接口视图
	 */
	public static AgentSessionVO from(AgentSessionDTO item) {
		return new AgentSessionVO(item.sessionId(), item.release(), item.runs(), item.retained(), item.lastTime());
	}

	@Override
	public String toString() {
		return "AgentSessionVO[redacted]";
	}
}
