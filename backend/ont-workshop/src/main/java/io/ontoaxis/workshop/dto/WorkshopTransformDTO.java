package io.ontoaxis.workshop.dto;

/**
 * 按引用计算的变量转换。
 *
 * @param kind 转换类型
 * @param left 输入变量标识
 * @param right 第二个输入变量标识，单输入转换为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopTransformDTO(String kind, String left, String right) {

}
