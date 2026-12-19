package io.ontoaxis.aip.dto;

/**
 * 本轮选择发送的前文
 *
 * @param question 此前问题
 * @param answer 此前回答
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentHistoryDTO(String question, String answer) {
	@Override
	public String toString() {
		return "AgentHistoryDTO[redacted]";
	}
}
