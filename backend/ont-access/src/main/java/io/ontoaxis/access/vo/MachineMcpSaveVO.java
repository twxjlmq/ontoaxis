package io.ontoaxis.access.vo;

import java.util.Set;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

/**
 * 保存机器应用 MCP 授权。
 *
 * @param version 应用版本
 * @param tools 允许的工具
 * @param resources 允许的资源及版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "保存机器应用 MCP 授权")
public record MachineMcpSaveVO(
		@Schema(description = "应用版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long version,
		@Schema(description = "允许的工具", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(
				max = 100) Set<@NotBlank @Size(max = 96) String> tools,
		@Schema(description = "允许的资源及版本", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(
				max = 100) Set<@NotBlank @Size(max = 96) String> resources) {
}
