package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentRunSummaryDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "助手运行摘要")
public record AgentRunSummaryVO(
		@Schema(description = "请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Schema(description = "发布版本，试聊为零", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "运行状态 RUNNING、SUCCEEDED 或 FAILED",
				requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "耗时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "步骤摘要，不含输入或结果", requiredMode = Schema.RequiredMode.REQUIRED) List<AgentStepVO> steps,
		@Schema(description = "本人反馈，未提交时为空", nullable = true,
				requiredMode = Schema.RequiredMode.REQUIRED) Boolean helpful,
		@Schema(description = "发起与最近修改记录", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {
	/**
	 * @param item 服务结果
	 * @return 助手运行摘要视图
	 */
	public static AgentRunSummaryVO from(AgentRunSummaryDTO item) {
		return new AgentRunSummaryVO(item.requestId(), item.release(), item.status(), item.elapsedMs(),
				item.steps().stream().map(AgentStepVO::from).toList(), item.helpful(), item.audit());
	}
}
