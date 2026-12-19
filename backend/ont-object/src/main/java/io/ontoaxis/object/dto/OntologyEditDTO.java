package io.ontoaxis.object.dto;

/**
 * 固定动作版本的本体编辑。来源、目标及关联标识可用 @1 指代第一步结果，同一函数内部绑定填零版本。
 *
 * @param actionId 已发布动作标识
 * @param request 变更参数和预期版本，正式执行时需提供每步独立且重试不变的请求标识
 * @param preparedSteps 仅由评估服务提供的前置动作数，引用这些动作的外部输入还须匹配准确版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record OntologyEditDTO(String actionId, ActionRequestDTO request, int preparedSteps) {
	/** 普通场景不允许以外部输入引用其他函数的动作。 */
	public OntologyEditDTO(String actionId, ActionRequestDTO request) {
		this(actionId, request, 0);
	}
}
