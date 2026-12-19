package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.EvalModelDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 实验引用的模型，不允许客户端提供连接地址。
 *
 * @param providerId 注册标识
 * @param providerVersion 固定版本
 * @param model 模型名称
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "组合实验模型")
public record EvalModelVO(
		@Schema(description = "注册标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 64) String providerId,
		@Schema(description = "配置版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long providerVersion,
		@Schema(description = "模型名",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 128) String model) {
	/**
	 * @return 版本化模型
	 */
	public EvalModelDTO toDTO() {
		return new EvalModelDTO(providerId, providerVersion, model.strip());
	}
}
