package io.ontoaxis.aip.dto;

/**
 * 血缘图中单个授权执行资源的模型用量。
 *
 * @param kind 资源类型
 * @param resourceId 资源标识
 * @param calls 直接请求数
 * @param reported 完整上报次数
 * @param tokens 已上报 Token
 * @author 乌草坡
 * @since 0.1.0
 */
public record ResourceUsageDTO(String kind, String resourceId, long calls, long reported, long tokens) {
}
