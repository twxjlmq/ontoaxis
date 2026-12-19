package io.ontoaxis.app.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 当前动作提交条件诊断，不包含条件值及实例值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "当前动作提交条件诊断，不包含条件值及实例值")
public record LineageActionAccessVO(
		@Schema(description = "动作类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "动作版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "适用对象类型", requiredMode = Schema.RequiredMode.REQUIRED) String typeId,
		@Schema(description = "动作效果", requiredMode = Schema.RequiredMode.REQUIRED) String effect,
		@Schema(description = "可见的条件属性编码", requiredMode = Schema.RequiredMode.REQUIRED) String conditionField,
		@Schema(description = "是否需要审批", requiredMode = Schema.RequiredMode.REQUIRED) boolean requiresReview,
		@Schema(description = "PASSED、BLOCKED 或 UNKNOWN", requiredMode = Schema.RequiredMode.REQUIRED) String status,
		@Schema(description = "逐项检查结果",
				requiredMode = Schema.RequiredMode.REQUIRED) List<LineageActionCheckVO> checks) {
}
