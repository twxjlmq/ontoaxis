package io.ontoaxis.aip.vo;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.ontoaxis.aip.dto.EvalCaseDTO;
import io.ontoaxis.aip.dto.EvalMetricDTO;
import io.ontoaxis.aip.dto.EvalSuiteDefinitionDTO;
import io.ontoaxis.aip.dto.EvalTargetDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 独立套件的目标、映射、用例和联合判定规则。
 *
 * @param name 套件名称
 * @param targets 测试目标
 * @param cases 共享用例
 * @param metrics 评估指标
 * @param columns 显式列顺序，避免数据库重排属性
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSuiteDefinitionVO(
		@Schema(description = "套件名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100) String name,
		@Schema(description = "测试目标", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(min = 1,
				max = 4) List<@NotNull EvalTargetDTO> targets,
		@Schema(description = "共享用例", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(min = 1,
				max = 8) List<@NotNull EvalCaseDTO> cases,
		@Schema(description = "评估指标", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(min = 0,
				max = 8) List<@NotNull EvalMetricDTO> metrics,
		@Schema(description = "用例列顺序", requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(min = 0,
				max = 24) List<@NotNull String> columns) {

	/**
	 * @return 去除请求层约束后的业务定义
	 */
	public EvalSuiteDefinitionDTO toDTO() {
		return new EvalSuiteDefinitionDTO(name, targets, cases, metrics, columns);
	}

	@Override
	public String toString() {
		return "EvalSuiteDefinitionVO[redacted]";
	}
}
