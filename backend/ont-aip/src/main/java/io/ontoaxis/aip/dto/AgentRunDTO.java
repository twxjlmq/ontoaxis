package io.ontoaxis.aip.dto;

import java.util.List;
import java.util.Map;

/**
 * 个人助手试用或正式问答
 *
 * @param requestId 本轮唯一标识
 * @param sessionId 对话标识
 * @param release 发布版本，零为试聊
 * @param definition 试用时的编辑内容
 * @param question 当前问题
 * @param history 确认外发的前文
 * @param variables 文本变量值
 * @param objectFields 各对象范围获准外发的属性
 * @param confirmed 已核对模型和外发范围
 * @param keepHistory 仅本次正式问答允许在服务端留存
 * @param nativeTools 使用模型原生工具协议
 * @param objectSets 当前会话静态集合，缺省使用初始范围，空列表保留空集合
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentRunDTO(String requestId, String sessionId, long release, AgentDefinitionDTO definition,
		String question, List<AgentHistoryDTO> history, Map<String, String> variables, boolean confirmed,
		boolean nativeTools, Map<String, List<String>> objectFields, boolean keepHistory,
		Map<String, List<String>> objectSets) {

	/**
	 * 未声明集合回写的调用沿用初始行为。
	 * @param requestId 本轮唯一标识
	 * @param sessionId 对话标识
	 * @param release 发布版本，零为试聊
	 * @param definition 试用时的编辑内容
	 * @param question 当前问题
	 * @param history 确认外发的前文
	 * @param variables 文本变量值
	 * @param objectFields 各对象范围获准外发的属性
	 * @param confirmed 已核对模型和外发范围
	 * @param keepHistory 仅本次正式问答允许在服务端留存
	 * @param nativeTools 使用模型原生工具协议
	 */
	public AgentRunDTO(String requestId, String sessionId, long release, AgentDefinitionDTO definition, String question,
			List<AgentHistoryDTO> history, Map<String, String> variables, boolean confirmed, boolean nativeTools,
			Map<String, List<String>> objectFields, boolean keepHistory) {
		this(requestId, sessionId, release, definition, question, history, variables, confirmed, nativeTools,
				objectFields, keepHistory, Map.of());
	}

	@Override
	public String toString() {
		return "AgentRunDTO[redacted]";
	}
}
