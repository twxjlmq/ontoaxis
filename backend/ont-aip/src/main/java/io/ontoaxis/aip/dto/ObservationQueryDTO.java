package io.ontoaxis.aip.dto;

/**
 * 执行历史及图表共用的查询条件。
 *
 * @param keyword 资源名、错误码或请求标识
 * @param kind 资源类型
 * @param resourceId 指定资源，空为全部
 * @param model 精确模型名称
 * @param status 执行状态
 * @param days 最近天数
 * @param page 页码
 * @param pageSize 每页数量
 * @param includeResources 是否包含资源用量统计
 * @param release 运行版本，零为试跑
 * @param minMs 最小耗时毫秒
 * @param maxMs 最大耗时毫秒
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObservationQueryDTO(String keyword, String kind, String resourceId, String model, String status, int days,
		int page, int pageSize, boolean includeResources, Long release, Long minMs, Long maxMs) {
}
