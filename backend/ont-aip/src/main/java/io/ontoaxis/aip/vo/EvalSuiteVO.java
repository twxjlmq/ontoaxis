package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.EvalSuiteDefinitionDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 个人评估套件。
 *
 * @param id 套件标识
 * @param version 修订号
 * @param definition 测试定义
 * @param audit 审计信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record EvalSuiteVO(@Schema(description = "套件标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "修订号", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "测试定义", requiredMode = Schema.RequiredMode.REQUIRED) EvalSuiteDefinitionDTO definition,
		@Schema(description = "审计信息", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	@Override
	public String toString() {
		return "EvalSuiteVO[redacted]";
	}
}
