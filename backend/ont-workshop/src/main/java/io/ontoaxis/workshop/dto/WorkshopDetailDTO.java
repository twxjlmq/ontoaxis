package io.ontoaxis.workshop.dto;

/**
 * 应用详情。
 *
 * @param summary 应用摘要
 * @param definition 应用定义
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopDetailDTO(WorkshopSummaryDTO summary, WorkshopDefinitionDTO definition) {

}
