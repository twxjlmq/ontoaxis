package io.ontoaxis.aip.dto;

import java.util.Map;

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
public record AiLogicEditDTO(String block, String actionId, String actionName, String effect, String objectId,
		String targetId, String linkId, Map<String, String> before, Map<String, String> after) {

	/** 固定本次执行可见的编辑快照。 */
	public AiLogicEditDTO {
		before = Map.copyOf(before);
		after = Map.copyOf(after);
	}

	@Override
	public String toString() {
		return "AiLogicEditDTO[redacted]";
	}
}
