package io.ontoaxis.aip.dto;

/**
 * 助手版本详情。
 *
 * @param summary 摘要
 * @param definition 助手配置
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentDetailDTO(AgentSummaryDTO summary, AgentDefinitionDTO definition) {

}
