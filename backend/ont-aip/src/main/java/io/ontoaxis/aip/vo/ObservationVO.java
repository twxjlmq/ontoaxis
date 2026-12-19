package io.ontoaxis.aip.vo;

import java.util.List;

import io.ontoaxis.aip.dto.ObservationDTO;
import io.swagger.v3.oas.annotations.media.Schema;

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
public record ObservationVO(
		@Schema(description = "汇总指标", requiredMode = Schema.RequiredMode.REQUIRED) UsageBucketVO summary,
		@Schema(description = "按UTC日期汇总", requiredMode = Schema.RequiredMode.REQUIRED) List<UsageBucketVO> daily,
		@Schema(description = "按开始时间倒序排列的执行记录", requiredMode = Schema.RequiredMode.REQUIRED) List<ObservedRunVO> items,
		@Schema(description = "按需返回的血缘图资源用量") List<ResourceUsageVO> resources) {
	/**
	 * @param source 授权范围内的运行统计
	 * @return 页面可见摘要
	 */
	public static ObservationVO from(ObservationDTO source) {
		return new ObservationVO(UsageBucketVO.from(source.summary()),
				source.daily().stream().map(UsageBucketVO::from).toList(),
				source.items().stream().map(ObservedRunVO::from).toList(),
				source.resources().stream().map(ResourceUsageVO::from).toList());
	}

}
