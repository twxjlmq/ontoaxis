package io.ontoaxis.aip.dto;

/**
 * 固定发布版本调用量。
 *
 * @param release 发布版本
 * @param runs 累计调用次数
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentUsageDTO(long release, long runs) {

}
