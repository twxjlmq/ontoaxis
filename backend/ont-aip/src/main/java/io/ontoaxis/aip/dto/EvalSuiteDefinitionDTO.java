package io.ontoaxis.aip.dto;

import java.util.List;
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
public record EvalSuiteDefinitionDTO(
		@Schema(description = "套件名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "测试目标", requiredMode = Schema.RequiredMode.REQUIRED) List<EvalTargetDTO> targets,
		@Schema(description = "共享用例", requiredMode = Schema.RequiredMode.REQUIRED) List<EvalCaseDTO> cases,
		@Schema(description = "评估指标", requiredMode = Schema.RequiredMode.REQUIRED) List<EvalMetricDTO> metrics,
		@Schema(description = "用例列顺序", requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<String> columns) {

	/** 省略列时从所有行和场景绑定提取列名。 */
	public EvalSuiteDefinitionDTO {
		if (columns == null && cases != null) {
			var names = new java.util.LinkedHashSet<String>();
			for (var item : cases) {
				if (item == null)
					continue;
				if (item.values() != null)
					names.addAll(item.values().keySet());
				if (item.scenario() != null)
					names.addAll(item.scenario().inputs().keySet());
			}
			columns = List.copyOf(names);
		}
	}

	@Override
	public String toString() {
		return "EvalSuiteDefinitionDTO[redacted]";
	}
}
