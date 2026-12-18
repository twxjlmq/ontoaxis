package io.ontoaxis.logic.dto;

/**
 * 函数详情。
 *
 * @param summary 函数摘要
 * @param definition 函数定义
 * @author 乌草坡
 * @since 0.1.0
 */
public record LogicDetailDTO(LogicSummaryDTO summary, LogicDefinitionDTO definition) {

}
