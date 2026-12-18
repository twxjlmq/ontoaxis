package io.ontoaxis.automation.vo;

import io.ontoaxis.automation.dto.AutomationStepRunDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 单步执行摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "单步执行摘要")
public record AutomationStepRunVO(
		@Schema(description = "步骤序号", requiredMode = Schema.RequiredMode.REQUIRED) int position,
		@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "步骤类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "执行状态", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "执行结论", requiredMode = Schema.RequiredMode.REQUIRED) String message) {
	/**
	 * @return 单步执行摘要
	 */
	public static AutomationStepRunVO from(AutomationStepRunDTO item) {
		return new AutomationStepRunVO(item.position(), item.name(), item.kind(), item.status(), item.message());
	}

}
