package io.ontoaxis.workshop.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.workshop.dto.WorkshopDateTimeDTO;
import io.ontoaxis.workshop.enums.WorkshopTimePrecision;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 日期时间显示设置。
 *
 * @param zone IANA 时区标识，空串使用浏览器本地时区
 * @param editable 运行时是否允许用户切换时区
 * @param precision 时间精度
 * @param hour12 是否使用 12 小时制
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "日期时间显示设置")
public record WorkshopDateTimeVO(
		@NotNull @Size(max = 64) @Schema(description = "IANA 时区标识，空串使用浏览器本地时区",
				requiredMode = Schema.RequiredMode.REQUIRED) String zone,
		@NotNull @Schema(description = "运行时是否允许用户切换时区", requiredMode = Schema.RequiredMode.REQUIRED) Boolean editable,
		@NotNull @EnumValue(enumClass = WorkshopTimePrecision.class) @Schema(description = "时间精度",
				requiredMode = Schema.RequiredMode.REQUIRED,
				implementation = WorkshopTimePrecision.class) String precision,
		@NotNull @Schema(description = "是否使用 12 小时制", requiredMode = Schema.RequiredMode.REQUIRED) Boolean hour12) {

	/**
	 * @param item 日期时间显示设置快照
	 * @return 接口展示值
	 */
	public static WorkshopDateTimeVO from(WorkshopDateTimeDTO item) {
		return new WorkshopDateTimeVO(item.zone(), item.editable(), item.precision(), item.hour12());
	}

	/**
	 * @return 校验后的日期时间显示设置
	 */
	public WorkshopDateTimeDTO toDTO() {
		return new WorkshopDateTimeDTO(zone, editable, precision, hour12);
	}

	/**
	 * @param key 未知字段
	 * @param value 传入值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("应用配置包含未声明的字段");
	}

}
