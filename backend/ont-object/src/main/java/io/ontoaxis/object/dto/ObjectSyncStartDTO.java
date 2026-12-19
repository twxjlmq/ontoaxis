package io.ontoaxis.object.dto;

/**
 * 同步领取结果。仅新启动的运行附带固定版本定义，重复请求只返回原运行。
 *
 * @param run 本次领取或重放的运行
 * @param definition 仅供新启动运行读取的定义，重放时为空
 * @param lowerBound 已提交且同范围的增量读取下界，全量或首次读取为空串
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSyncStartDTO(ObjectSyncRunDTO run, ObjectTypeDefinitionDTO definition, String lowerBound) {
}
