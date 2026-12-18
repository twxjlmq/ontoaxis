package io.ontoaxis.object.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 变更对象同步计划。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "变更对象同步计划")
public record ObjectScheduleWriteVO(
		@NotNull @PositiveOrZero @Schema(description = "计划并发版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Positive @Schema(description = "生效对象类型版本", requiredMode = Schema.RequiredMode.REQUIRED) Long release,
		@NotNull @PositiveOrZero @Max(10080) @Schema(description = "零关闭或十五至一万零八十分钟",
				requiredMode = Schema.RequiredMode.REQUIRED) Integer intervalMinutes) {

	/**
	 * 禁止通过计划请求更换执行主体或设置服务端调度状态。
	 * @param key 未声明的请求字段
	 * @param value 待转换的值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("同步计划含有不支持的字段");
	}

}
