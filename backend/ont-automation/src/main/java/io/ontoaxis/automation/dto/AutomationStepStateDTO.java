package io.ontoaxis.automation.dto;

/**
 * 内部恢复状态。计算结果仅在后续步骤依赖时暂存，不进入运行摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationStepStateDTO(int position, String effectId, String status, String output, Long objectVersion) {
	/**
	 * @return 同一幂等标识下的步骤执行结论
	 */
	public AutomationStepStateDTO finish(String state, String value, Long version) {
		return new AutomationStepStateDTO(position, effectId, state, value, version);
	}
}
