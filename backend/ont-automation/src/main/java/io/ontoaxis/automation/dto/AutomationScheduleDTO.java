package io.ontoaxis.automation.dto;

/**
 * 定时与集合阈值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationScheduleDTO(String frequency, int minutes, String time, int weekday, String zone, String missed,
		String thresholdOperator, long threshold, String memberMode, String setId, Long setVersion) {

	/** 历史定义默认按数量判断，不绑定已保存集合。 */
	public AutomationScheduleDTO {
		memberMode = memberMode == null ? "COUNT" : memberMode;
		setId = setId == null ? "" : setId;
		setVersion = setVersion == null ? 0L : setVersion;
	}

	/** 原始计数计划。 */
	public AutomationScheduleDTO(String frequency, int minutes, String time, int weekday, String zone, String missed,
			String thresholdOperator, long threshold) {
		this(frequency, minutes, time, weekday, zone, missed, thresholdOperator, threshold, "COUNT", "", 0L);
	}
}
