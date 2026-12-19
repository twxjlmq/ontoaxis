package io.ontoaxis.aip.dto;

import java.util.List;
import java.util.Map;

/**
 * 助手答复及待核对的动作建议
 *
 * @param requestId 请求标识
 * @param answer 答复
 * @param steps 步骤
 * @param references 知识依据
 * @param objectCitations 本轮检索到的对象
 * @param variables 返回的文本变量
 * @param actionId 建议动作标识
 * @param actionVersion 建议版本
 * @param parameters 供用户核对的参数
 * @param objectSets 成功完成本轮后写入的集合，未更新的变量不返回
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentAnswerDTO(String requestId, String answer, List<AgentStepDTO> steps,
		List<ChatReferenceDTO> references, List<AgentObjectCitationDTO> objectCitations, Map<String, String> variables,
		String actionId, long actionVersion, Map<String, String> parameters, Map<String, List<String>> objectSets) {

	/**
	 * 未声明集合回写的调用沿用初始行为。
	 * @param requestId 请求标识
	 * @param answer 答复
	 * @param steps 步骤
	 * @param references 知识依据
	 * @param objectCitations 本轮检索到的对象
	 * @param variables 返回的文本变量
	 * @param actionId 建议动作标识
	 * @param actionVersion 建议版本
	 * @param parameters 供用户核对的参数
	 */
	public AgentAnswerDTO(String requestId, String answer, List<AgentStepDTO> steps, List<ChatReferenceDTO> references,
			List<AgentObjectCitationDTO> objectCitations, Map<String, String> variables, String actionId,
			long actionVersion, Map<String, String> parameters) {
		this(requestId, answer, steps, references, objectCitations, variables, actionId, actionVersion, parameters,
				Map.of());
	}

	@Override
	public String toString() {
		return "AgentAnswerDTO[redacted]";
	}
}
