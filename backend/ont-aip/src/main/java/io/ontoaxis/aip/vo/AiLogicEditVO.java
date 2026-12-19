package io.ontoaxis.aip.vo;

import java.util.Map;
import io.ontoaxis.aip.dto.AiLogicEditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 本体编辑明细。
 *
 * @param block 步骤名称
 * @param actionId 动作标识
 * @param actionName 动作名称
 * @param effect 动作效果
 * @param objectId 来源对象或模拟引用
 * @param targetId 目标对象或模拟引用
 * @param linkId 关联标识或模拟引用
 * @param before 编辑前的可见属性
 * @param after 编辑后的可见属性
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "本体编辑明细")
public record AiLogicEditVO(@Schema(description = "步骤名称", requiredMode = Schema.RequiredMode.REQUIRED) String block,
		@Schema(description = "动作标识", requiredMode = Schema.RequiredMode.REQUIRED) String actionId,
		@Schema(description = "动作名称", requiredMode = Schema.RequiredMode.REQUIRED) String actionName,
		@Schema(description = "动作效果", requiredMode = Schema.RequiredMode.REQUIRED) String effect,
		@Schema(description = "来源对象或模拟引用", requiredMode = Schema.RequiredMode.REQUIRED) String objectId,
		@Schema(description = "目标对象或模拟引用", requiredMode = Schema.RequiredMode.REQUIRED) String targetId,
		@Schema(description = "关联标识或模拟引用", requiredMode = Schema.RequiredMode.REQUIRED) String linkId,
		@Schema(description = "编辑前的可见属性", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> before,
		@Schema(description = "编辑后的可见属性", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> after) {
	/**
	 * 将模拟或正式结果映射为视图。
	 * @param edit 本次变更
	 * @return 可见编辑明细
	 */
	public static AiLogicEditVO from(AiLogicEditDTO edit) {
		return new AiLogicEditVO(edit.block(), edit.actionId(), edit.actionName(), edit.effect(), edit.objectId(),
				edit.targetId(), edit.linkId(), edit.before(), edit.after());
	}

	@Override
	public String toString() {
		return "AiLogicEditVO[redacted]";
	}
}
