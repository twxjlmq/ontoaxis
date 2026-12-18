package io.ontoaxis.automation.dto;

/**
 * 自动化规则详情。
 *
 * @param summary 规则摘要
 * @param definition 工作定义或指定发布快照
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationDetailDTO(AutomationSummaryDTO summary, AutomationDefinitionDTO definition) {

}
