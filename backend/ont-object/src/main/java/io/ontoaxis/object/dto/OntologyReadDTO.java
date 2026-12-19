package io.ontoaxis.object.dto;

/**
 * 计划依赖的对象版本，在正式变更事务中按原先读取时机核对。
 *
 * @param afterStep 已执行的动作数，零表示首个动作前
 * @param typeId 对象类型
 * @param objectId 对象标识或前序动作引用
 * @param version 预览时读取的对象版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record OntologyReadDTO(int afterStep, String typeId, String objectId, long version) {
}
