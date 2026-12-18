package io.ontoaxis.automation.dto;

/**
 * 单步执行摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationStepRunDTO(int position, String name, String kind, String status, String message) {
}
