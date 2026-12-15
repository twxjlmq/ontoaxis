package io.ontoaxis.basic.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 保存个人时区。
 *
 * @param timeZone 时区，空字符串跟随设备
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存个人时区")
public record SaveTimeZoneVO(@Schema(description = "时区，空字符串跟随设备",
		requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 64) String timeZone) {

}
