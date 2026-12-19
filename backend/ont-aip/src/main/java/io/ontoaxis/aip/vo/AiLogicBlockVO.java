package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AiLogicBlockDTO;
import io.ontoaxis.aip.dto.AiLogicSetDTO;
import io.ontoaxis.aip.enums.AiLogicBlockKind;
import io.ontoaxis.core.validation.EnumValue;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.Map;

/**
 * AI 函数步骤。
 *
 * @param name 变量名
 * @param kind 步骤类型
 * @param prompt 指令、常量或比较文本
 * @param resourceId 依赖资源标识
 * @param version 依赖版本
 * @param model 模型名称
 * @param bindings 参数到变量的绑定
 * @param sets 函数参数到已保存集合的绑定
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "AI 函数步骤")
public record AiLogicBlockVO(
		@NotNull @Size(max = 64) @Schema(description = "变量名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotBlank @Size(max = 20) @EnumValue(enumClass = AiLogicBlockKind.class) @Schema(
				implementation = AiLogicBlockKind.class, description = "步骤类型",
				requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@NotNull @Size(max = 4000) @Schema(description = "指令、常量或比较文本",
				requiredMode = Schema.RequiredMode.REQUIRED) String prompt,
		@NotNull @Size(max = 128) @Schema(description = "依赖资源标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String resourceId,
		@NotNull @PositiveOrZero @Schema(description = "依赖版本",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Size(max = 200) @Schema(description = "模型名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String model,
		@NotNull @Size(max = 32) @Schema(description = "参数到变量的绑定",
				requiredMode = Schema.RequiredMode.REQUIRED) Map<@NotBlank @Size(max = 64) String, @NotBlank @Size(
						max = 64) String> bindings,
		@Size(max = 12) @Schema(
				description = "固定版本集合参数") Map<@NotBlank @Size(max = 64) String, @NotNull AiLogicSetDTO> sets) {

	/**
	 * @return 业务定义
	 */
	public AiLogicBlockDTO toDTO() {
		return new AiLogicBlockDTO(name, kind, prompt, resourceId, version, model, bindings, sets);
	}

	/**
	 * @param item AI 函数步骤
	 * @return 接口视图
	 */
	public static AiLogicBlockVO from(AiLogicBlockDTO item) {
		return new AiLogicBlockVO(item.name(), item.kind(), item.prompt(), item.resourceId(), item.version(),
				item.model(), item.bindings(), item.sets());
	}

	@Override
	public String toString() {
		return "AiLogicBlockVO[redacted]";
	}
}
