package io.ontoaxis.automation.dto;

/**
 * 定时与集合阈值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationScheduleDTO(String frequency, int minutes, String time, int weekday, String zone, String missed,
		String thresholdOperator, long threshold) {
}
