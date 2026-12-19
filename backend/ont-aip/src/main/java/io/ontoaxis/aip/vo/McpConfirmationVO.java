package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import io.ontoaxis.aip.dto.McpConfirmationDTO;

/**
 * 等待本人确认的 MCP 动作
 *
 * @param id 确认标识
 * @param actionId 动作标识
 * @param name 动作名称
 * @param version 动作版本
 * @param effect 动作效果
 * @param approvalRequired 本人确认后是否仍需审批
 * @param credentialId 发起令牌标识
 * @param createdAt 创建时间
 * @param expiresAt 确认截止时间
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "等待本人确认的 MCP 动作")
public record McpConfirmationVO(@Schema(description = "确认标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "动作标识", requiredMode = Schema.RequiredMode.REQUIRED) String actionId,
		@Schema(description = "动作名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "动作版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "动作效果", requiredMode = Schema.RequiredMode.REQUIRED) String effect,
		@Schema(description = "本人确认后是否仍需审批", requiredMode = Schema.RequiredMode.REQUIRED) boolean approvalRequired,
		@Schema(description = "发起令牌标识", requiredMode = Schema.RequiredMode.REQUIRED) String credentialId,
		@Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime createdAt,
		@Schema(description = "确认截止时间", requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime expiresAt) {
	/** 转换为本人可查看的元数据。 */
	public static McpConfirmationVO from(McpConfirmationDTO value) {
		return new McpConfirmationVO(value.id(), value.actionId(), value.name(), value.version(), value.effect(),
				value.approvalRequired(), value.credentialId(), value.createdAt(), value.expiresAt());
	}
}
