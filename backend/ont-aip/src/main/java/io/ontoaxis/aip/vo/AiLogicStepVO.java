package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AiLogicStepDTO;
import io.ontoaxis.aip.enums.AiLogicBlockKind;
import io.ontoaxis.core.validation.EnumValue;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * AI 函数单步调试结果。
 *
 * @param name 变量名
 * @param kind 步骤类型
 * @param value 返回值
 * @param elapsedMs 耗时毫秒
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "AI 函数单步调试结果")
public record AiLogicStepVO(@Schema(description = "变量名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@EnumValue(enumClass = AiLogicBlockKind.class) @Schema(implementation = AiLogicBlockKind.class,
				description = "步骤类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "返回值", requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@Schema(description = "耗时毫秒", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs) {

	/**
	 * @param item AI 函数单步调试结果
	 * @return 接口视图
	 */
	public static AiLogicStepVO from(AiLogicStepDTO item) {
		return new AiLogicStepVO(item.name(), item.kind(), item.value(), item.elapsedMs());
	}

	@Override
	public String toString() {
		return "AiLogicStepVO[redacted]";
	}
}
