package io.ontoaxis.aip.dto;

import java.util.List;

/**
 * 同一查询范围的指标、趋势和执行历史。
 *
 * @param summary 汇总指标
 * @param daily 按UTC日期汇总
 * @param items 按开始时间倒序排列的执行记录
 * @param resources 按需加载的血缘图用量
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObservationDTO(UsageBucketDTO summary, List<UsageBucketDTO> daily, List<ObservedRunDTO> items,
		List<ResourceUsageDTO> resources) {
}
