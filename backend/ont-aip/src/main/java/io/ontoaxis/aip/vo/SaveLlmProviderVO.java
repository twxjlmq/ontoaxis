package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.SaveLlmProviderDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 注册或编辑提供商，密钥仅允许写入。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "注册模型接入点及允许调用的模型")
public record SaveLlmProviderVO(@NotBlank @Size(max = 80) @Schema(description = "提供商名称") String name,
		@Pattern(regexp = "[a-zA-Z0-9_-]{1,64}") @Schema(description = "模板标识，自定义时省略") String preset,
		@NotBlank @Size(max = 1024) @Schema(description = "完整 Chat Completions 接口地址") String endpoint,
		@Size(max = 4096) @Pattern(regexp = "[!-~]*") @Schema(description = "API 密钥，编辑时留空沿用原值",
				accessMode = Schema.AccessMode.WRITE_ONLY) String apiKey,
		@Schema(description = "明确移除已保存的密钥") boolean clearApiKey,
		@NotNull @Size(min = 1, max = 20) @Schema(
				description = "允许调用的模型标识") List<@NotNull @Pattern(regexp = "[a-zA-Z0-9_./:@+-]{1,128}") String> models,
		@NotNull @Schema(description = "是否启用") Boolean enabled,
		@NotNull @PositiveOrZero @Schema(description = "预期版本，注册时为零") Long version) {
	/** 构造仅供本次保存使用的命令。 */
	public SaveLlmProviderDTO toDTO() {
		return new SaveLlmProviderDTO(name, preset, endpoint, apiKey, clearApiKey, models, enabled, version);
	}

	@Override
	public String toString() {
		return "SaveLlmProviderVO[redacted]";
	}
}
