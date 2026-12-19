package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.swagger.v3.oas.annotations.media.Schema;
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
 * @param objectSets 本轮写入的会话集合
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "助手答复及待核对的动作建议")
public record AgentAnswerVO(@Schema(description = "请求标识", requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Schema(description = "答复", requiredMode = Schema.RequiredMode.REQUIRED) String answer,
		@Schema(description = "步骤", requiredMode = Schema.RequiredMode.REQUIRED) List<AgentStepVO> steps,
		@Schema(description = "知识依据", requiredMode = Schema.RequiredMode.REQUIRED) List<ChatReferenceVO> references,
		@Schema(description = "本轮检索到的对象",
				requiredMode = Schema.RequiredMode.REQUIRED) List<AgentObjectCitationVO> objectCitations,
		@Schema(description = "返回的文本变量", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> variables,
		@Schema(description = "建议动作标识", requiredMode = Schema.RequiredMode.REQUIRED) String actionId,
		@Schema(description = "建议版本", requiredMode = Schema.RequiredMode.REQUIRED) Long actionVersion,
		@Schema(description = "供用户核对的参数", requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> parameters,
		@Schema(description = "成功完成时更新的会话集合，键为变量名") Map<String, List<String>> objectSets) {
	/**
	 * @param item 业务结果
	 * @return 响应视图
	 */
	public static AgentAnswerVO from(AgentAnswerDTO item) {
		return new AgentAnswerVO(item.requestId(), item.answer(), item.steps().stream().map(AgentStepVO::from).toList(),
				item.references().stream().map(r -> new ChatReferenceVO(r.id(), r.release())).toList(),
				item.objectCitations().stream().map(AgentObjectCitationVO::from).toList(), item.variables(),
				item.actionId(), item.actionVersion(), item.parameters(), item.objectSets());
	}

	@Override
	public String toString() {
		return "AgentAnswerVO[redacted]";
	}
}
