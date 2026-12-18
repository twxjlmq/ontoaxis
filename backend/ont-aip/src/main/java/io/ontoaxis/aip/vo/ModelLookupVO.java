package io.ontoaxis.aip.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 获取可选模型的临时凭据，不保存请求内容。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "查询兼容接口的模型目录")
public record ModelLookupVO(@NotBlank @Size(max = 1024) @Schema(description = "服务地址") String endpoint,
		@Pattern(regexp = "[!-~]*") @Size(max = 4096) @Schema(description = "本次查询的密钥",
				accessMode = Schema.AccessMode.WRITE_ONLY) String apiKey,
		@Schema(description = "不使用已保存密钥") boolean clearApiKey,
		@NotNull @PositiveOrZero @Schema(description = "编辑前的版本，新建时为零") Long version) {
	@Override
	public String toString() {
		return "ModelLookupVO[redacted]";
	}
}
