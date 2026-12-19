package io.ontoaxis.aip.dto;

/**
 * AI 函数详情。
 *
 * @param summary 修订摘要
 * @param definition 编排定义
 * @author 乌草坡
 * @since 0.1.0
 */
public record AiLogicDetailDTO(AiLogicSummaryDTO summary, AiLogicDefinitionDTO definition) {
}
