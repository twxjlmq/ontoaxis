package io.ontoaxis.basic.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 调整本地访问状态。
 *
 * @param subject 用户标识
 * @param suspended 暂停访问
 * @param version 访问状态版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "调整本地访问状态")
public record DirectoryAccessVO(
		@Schema(description = "用户标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 255) String subject,
		@Schema(description = "暂停访问", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean suspended,
		@Schema(description = "访问状态版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long version) {

}
