package io.ontoaxis.basic.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 个人资料与偏好。
 *
 * @param issuer 身份来源
 * @param subject 稳定身份标识
 * @param timeZone 当前时区，空字符串跟随设备
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "个人资料与偏好")
public record ProfileVO(@Schema(description = "身份来源", requiredMode = Schema.RequiredMode.REQUIRED) String issuer,
		@Schema(description = "稳定身份标识", requiredMode = Schema.RequiredMode.REQUIRED) String subject,
		@Schema(description = "当前时区，空字符串跟随设备", requiredMode = Schema.RequiredMode.REQUIRED) String timeZone) {

}
