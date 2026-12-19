package io.ontoaxis.aip.dto;

import java.time.OffsetDateTime;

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
public record McpConfirmationDTO(String id, String actionId, String name, long version, String effect,
		boolean approvalRequired, String credentialId, OffsetDateTime createdAt, OffsetDateTime expiresAt) {

}
