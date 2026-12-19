package io.ontoaxis.object.dto;

/**
 * 领取结果与固定的关联版本。
 *
 * @param run 已有或本次初始化的运行
 * @param definition 新领取时的固定定义，重放返回空
 * @param readId 内部数据集读取号，重放返回空
 * @param lowerBound 本次读取的已提交游标下界，无边界时为空串
 * @author 乌草坡
 * @since 0.1.0
 */
public record LinkSyncStartDTO(LinkSyncRunDTO run, LinkDefinitionDTO definition, String readId, String lowerBound) {
}
