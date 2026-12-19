package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 只报告预期影响，不返回原始属性值、请求号或确认凭证。
 *
 * @param preview 始终为预检
 * @param objectId 对象标识，新建预检为空
 * @param objectVersion 预期变更后的版本
 * @param linkId 待解除的关联标识，其他场景为空
 * @param changedFields 预期变化的属性名
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpActionPreviewDTO(boolean preview, String objectId, long objectVersion, String linkId,
		List<String> changedFields) {
	/** 固定本轮获准返回的内容。 */
	public McpActionPreviewDTO {
		changedFields = List.copyOf(changedFields);
	}

	@Override
	public String toString() {
		return "McpActionPreviewDTO[redacted]";
	}
}
