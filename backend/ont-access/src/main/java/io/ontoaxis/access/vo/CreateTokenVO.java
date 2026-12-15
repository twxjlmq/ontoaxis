package io.ontoaxis.access.vo;

import java.util.Set;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 创建个人令牌。
 *
 * @param name 名称
 * @param scopes 允许访问的功能编码
 * @param days 有效天数，默认 7 天，最多 30 天
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "创建个人令牌")
public record CreateTokenVO(
		@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String name,
		@Schema(description = "允许访问的功能编码",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotEmpty @Size(max = 32) Set<@NotBlank String> scopes,
		@Schema(description = "有效天数，默认 7 天，最多 30 天", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) @Min(1) @Max(30) Integer days) {

}
