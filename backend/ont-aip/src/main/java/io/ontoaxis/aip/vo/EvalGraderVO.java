package io.ontoaxis.aip.vo;

import java.util.Map;

import io.ontoaxis.aip.dto.EvalGraderDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 绑定已注册模型或确定性函数，执行时始终复核该版本。
 *
 * @param resourceId 提供商或函数标识
 * @param version 提供商配置版本或发布版
 * @param model 模型名
 * @param rubric 判分标准
 * @param bindings 形参到 actual 或 expected 的映射
 * @param direction MIN 设下限，MAX 设上限
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "模型裁判或已发布评估函数")
public record EvalGraderVO(
		@Schema(description = "模型提供商或评估函数标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 64) String resourceId,
		@Schema(description = "绑定版本",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Long version,
		@Schema(description = "模型") @Size(max = 128) String model,
		@Schema(description = "判分标准") @Size(max = 2000) String rubric,
		@Schema(description = "参数到 actual 或 expected 的映射") @Size(
				max = 32) Map<@NotBlank @Size(max = 64) String, @NotBlank @Size(max = 8) String> bindings,
		@Schema(description = "MIN 下限或 MAX 上限") @Size(max = 3) String direction) {
	/**
	 * @return 固定配置
	 */
	EvalGraderDTO toDTO() {
		return new EvalGraderDTO(resourceId, version, model, rubric, bindings, direction);
	}

	/**
	 * @param item 评估器配置，普通规则为空
	 * @return 接口配置
	 */
	static EvalGraderVO from(EvalGraderDTO item) {
		return item == null ? null : new EvalGraderVO(item.resourceId(), item.version(), item.model(), item.rubric(),
				item.bindings(), item.direction());
	}

	@Override
	public String toString() {
		return "EvalGraderVO[redacted]";
	}
}
