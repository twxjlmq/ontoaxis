package io.ontoaxis.aip.vo;

import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.aip.dto.AgentSessionTurnDTO;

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
@Schema(description = "助手正式会话的单轮记录")
public record AgentSessionTurnVO(
		@Schema(description = "请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Schema(description = "运行状态 RUNNING、SUCCEEDED 或 FAILED",
				requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "是否保留本轮问答", requiredMode = Schema.RequiredMode.REQUIRED) boolean retained,
		@Schema(description = "用户问题，未保留时为空串", requiredMode = Schema.RequiredMode.REQUIRED) String question,
		@Schema(description = "助手答复，未保留时为空串", requiredMode = Schema.RequiredMode.REQUIRED) String answer,
		@Schema(description = "本轮评价，未评价时为空", nullable = true,
				requiredMode = Schema.RequiredMode.REQUIRED) Boolean helpful,
		@Schema(description = "请求提交时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt) {
	/**
	 * @param item 经过授权的记录
	 * @return 接口视图
	 */
	public static AgentSessionTurnVO from(AgentSessionTurnDTO item) {
		return new AgentSessionTurnVO(item.requestId(), item.status(), item.retained(), item.question(), item.answer(),
				item.helpful(), item.createdAt());
	}

	@Override
	public String toString() {
		return "AgentSessionTurnVO[redacted]";
	}
}
