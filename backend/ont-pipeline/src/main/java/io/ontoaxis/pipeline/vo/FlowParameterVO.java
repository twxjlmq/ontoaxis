package io.ontoaxis.pipeline.vo;

import io.ontoaxis.pipeline.dto.FlowParameterDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 管道内的命名参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "管道内的命名参数。")
public record FlowParameterVO(
		@NotBlank @Size(max = 64) @Schema(description = "参数名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotBlank @Size(max = 16) @Schema(description = "文本、数字或布尔类型",
				requiredMode = Schema.RequiredMode.REQUIRED) String type,
		@NotNull @Size(max = 256) @Schema(description = "参数值",
				requiredMode = Schema.RequiredMode.REQUIRED) String value) {
	/**
	 * @return 供规则图保存和编译的配置
	 */
	public FlowParameterDTO toDTO() {
		return new FlowParameterDTO(name, type, value);
	}

	/**
	 * @param row 固定版本或草稿中的配置
	 * @return 编辑器可还原的配置
	 */
	public static FlowParameterVO fromDTO(FlowParameterDTO row) {
		return new FlowParameterVO(row.name(), row.type(), row.value());
	}
}
