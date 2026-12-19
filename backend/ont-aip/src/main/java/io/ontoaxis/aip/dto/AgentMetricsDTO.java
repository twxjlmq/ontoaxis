package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 正式助手使用情况。
 *
 * @param sessions 去重的会话数
 * @param users 使用人数
 * @param positive 有用评价数
 * @param negative 无用评价数
 * @param runs 运行总数
 * @param failed 失败总数
 * @param elapsedMs 已结束请求的平均毫秒数
 * @param usage 最近一百个使用过的发布版本的调用量
 * @author 乌草坡
 * @since 0.1.0
 */
public record AgentMetricsDTO(long sessions, long users, long positive, long negative, long runs, long failed,
		long elapsedMs, List<AgentUsageDTO> usage) {

}
