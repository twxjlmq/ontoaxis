package io.ontoaxis.workshop.dto;

/**
 * 组件聚合设置。
 *
 * @param operator 聚合方法
 * @param measure 数值属性编码，计数时为空
 * @param display 展示形式
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopAnalysisDTO(String operator, String measure, String display) {

}
