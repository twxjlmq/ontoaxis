package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentMetricsDTO;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "正式助手使用情况")
public record AgentMetricsVO(@Schema(description = "去重的会话数", requiredMode = Schema.RequiredMode.REQUIRED) long sessions,
		@Schema(description = "使用人数", requiredMode = Schema.RequiredMode.REQUIRED) long users,
		@Schema(description = "有用评价数", requiredMode = Schema.RequiredMode.REQUIRED) long positive,
		@Schema(description = "无用评价数", requiredMode = Schema.RequiredMode.REQUIRED) long negative,
		@Schema(description = "运行总数", requiredMode = Schema.RequiredMode.REQUIRED) long runs,
		@Schema(description = "失败总数", requiredMode = Schema.RequiredMode.REQUIRED) long failed,
		@Schema(description = "已结束请求的平均毫秒数", requiredMode = Schema.RequiredMode.REQUIRED) long elapsedMs,
		@Schema(description = "最近一百个使用过的发布版本的调用量",
				requiredMode = Schema.RequiredMode.REQUIRED) List<AgentUsageVO> usage) {
	/**
	 * @param item 服务结果
	 * @return 正式助手使用情况视图
	 */
	public static AgentMetricsVO from(AgentMetricsDTO item) {
		return new AgentMetricsVO(item.sessions(), item.users(), item.positive(), item.negative(), item.runs(),
				item.failed(), item.elapsedMs(), item.usage().stream().map(AgentUsageVO::from).toList());
	}
}
