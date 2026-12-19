package io.ontoaxis.automation.vo;

import io.ontoaxis.automation.dto.AutomationScheduleDTO;
import io.ontoaxis.automation.enums.AutomationFrequency;
import io.ontoaxis.automation.enums.AutomationMemberMode;
import io.ontoaxis.automation.enums.AutomationMissedPolicy;
import io.ontoaxis.automation.enums.AutomationThresholdOperator;
import io.ontoaxis.core.validation.EnumValue;
import io.swagger.v3.oas.annotations.media.Schema;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;

/**
 * 定时与集合阈值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "定时与集合阈值")
public record AutomationScheduleVO(
		@NotBlank @EnumValue(enumClass = AutomationFrequency.class) @Schema(implementation = AutomationFrequency.class,
				description = "执行频率", requiredMode = Schema.RequiredMode.REQUIRED) String frequency,
		@Min(1) @Max(10080) @Schema(description = "间隔分钟", requiredMode = Schema.RequiredMode.REQUIRED) int minutes,
		@NotBlank @Size(max = 5) @Schema(description = "本地时刻", requiredMode = Schema.RequiredMode.REQUIRED) String time,
		@Min(1) @Max(7) @Schema(description = "星期一至日为 1 至 7", requiredMode = Schema.RequiredMode.REQUIRED) int weekday,
		@NotBlank @Size(max = 80) @Schema(description = "时区标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String zone,
		@NotBlank @EnumValue(enumClass = AutomationMissedPolicy.class) @Schema(
				implementation = AutomationMissedPolicy.class, description = "错过时间点处理方式",
				requiredMode = Schema.RequiredMode.REQUIRED) String missed,
		@NotBlank @EnumValue(enumClass = AutomationThresholdOperator.class) @Schema(
				implementation = AutomationThresholdOperator.class, description = "计数比较符",
				requiredMode = Schema.RequiredMode.REQUIRED) String thresholdOperator,
		@Min(0) @Max(9007199254740991L) @Schema(description = "对象数阈值",
				requiredMode = Schema.RequiredMode.REQUIRED) long threshold,
		@EnumValue(enumClass = AutomationMemberMode.class) @Schema(description = "计数、逐个、进入或退出集合，默认按数量",
				implementation = AutomationMemberMode.class,
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String memberMode,
		@Size(max = 36) @Schema(description = "已保存集合标识，不选时为空",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String setId,
		@Min(0) @Schema(description = "已保存集合的固定版本，不选时为零",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) Long setVersion) {
	/**
	 * @return 定时与集合阈值
	 */
	public static AutomationScheduleVO from(AutomationScheduleDTO item) {
		return new AutomationScheduleVO(item.frequency(), item.minutes(), item.time(), item.weekday(), item.zone(),
				item.missed(), item.thresholdOperator(), item.threshold(), item.memberMode(), item.setId(),
				item.setVersion());
	}

	/**
	 * @return 定时与集合阈值的服务参数
	 */
	public AutomationScheduleDTO toDTO() {
		return new AutomationScheduleDTO(frequency, minutes, time, weekday, zone, missed, thresholdOperator, threshold,
				memberMode, setId, setVersion);
	}

	/** 防止客户端指定步骤完成状态等内部字段。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("自动化配置包含未声明的字段");
	}
}
