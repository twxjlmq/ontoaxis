package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.aip.dto.McpConfirmationStatusDTO;

/**
 * 动作确认或审批状态
 *
 * @param id 确认标识
 * @param status 等待确认、已拒绝、已过期或动作执行状态
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "动作确认或审批状态")
public record McpConfirmationStatusVO(
		@Schema(description = "确认标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "等待确认、已拒绝、已过期或动作执行状态", requiredMode = Schema.RequiredMode.REQUIRED) String status) {
	/** 转换为本人可查看的元数据。 */
	public static McpConfirmationStatusVO from(McpConfirmationStatusDTO value) {
		return new McpConfirmationStatusVO(value.id(), value.status());
	}
}
