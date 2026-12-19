package io.ontoaxis.aip.dto;

/**
 * 已产生动作建议的正式调用。
 *
 * @param agentId 产生建议的助手标识
 * @param release 助手发布版本
 * @param actionId 动作标识
 * @param actionVersion 动作目标版本
 * @param chatId 曾转入的会话，首次转入时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentHandoffDTO(String agentId, long release, String actionId, long actionVersion, String chatId) {

}
