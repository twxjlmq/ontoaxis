package io.ontoaxis.automation.dto;

import java.util.Map;

/**
 * 当前事件的授权视图。历史值只用于判断条件跃迁，不进入运行日志。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationEventDTO(long position, String id, long version, String kind, Map<String, String> fields,
		Map<String, String> previous, String actionRequestId) {
}
