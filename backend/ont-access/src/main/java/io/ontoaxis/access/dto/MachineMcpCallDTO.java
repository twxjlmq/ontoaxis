package io.ontoaxis.access.dto;

/**
 * 应用最近调用。
 *
 * @param tool 调用工具
 * @param status 调用结果
 * @param durationMs 耗时毫秒
 * @param createdAt 调用时间
 * @author 乌草坡
 * @since 0.1.0
 */
public record MachineMcpCallDTO(String tool, String status, long durationMs, String createdAt) {
}
