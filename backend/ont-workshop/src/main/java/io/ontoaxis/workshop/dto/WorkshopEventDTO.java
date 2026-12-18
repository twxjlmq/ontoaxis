package io.ontoaxis.workshop.dto;

/**
 * 按组件内顺序执行的界面事件。
 *
 * @param kind 事件类型
 * @param target 目标变量、页面或分区标识
 * @param source 赋值来源变量标识，其他事件为空
 * @param when 执行条件的布尔变量标识，无条件为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopEventDTO(String kind, String target, String source, String when) {

}
