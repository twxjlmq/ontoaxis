package io.ontoaxis.automation.dto;

/**
 * 首次判定或恢复时的事件上下文，拒绝原因非空时不执行效果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationAdmissionDTO(AutomationEventDTO event, String reason) {
}
