package io.ontoaxis.automation.dto;

import java.util.List;
import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 自动化运行摘要，不返回事件属性和函数值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationRunDTO(String id, String ruleId, long release, String eventId, long eventVersion, String kind,
		String status, String message, int attempts, String functionStatus, String actionStatus,
		String notificationStatus, RecordAuditDTO audit, List<AutomationStepRunDTO> steps) {
}
