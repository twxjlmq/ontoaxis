package io.ontoaxis.automation.dto;

/**
 * 仅本次测试返回函数值，不写入自动化运行摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationPreviewDTO(boolean matched, String message, String kind, String eventId, long eventVersion,
		String result) {
}
