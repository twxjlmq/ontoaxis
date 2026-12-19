package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.AgentUsageDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 固定发布版本调用量。
 *
 * @param release 发布版本
 * @param runs 累计调用次数
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "固定发布版本调用量")
public record AgentUsageVO(@Schema(description = "发布版本", requiredMode = Schema.RequiredMode.REQUIRED) long release,
		@Schema(description = "累计调用次数", requiredMode = Schema.RequiredMode.REQUIRED) long runs) {
	/**
	 * @param item 服务结果
	 * @return 固定发布版本调用量视图
	 */
	public static AgentUsageVO from(AgentUsageDTO item) {
		return new AgentUsageVO(item.release(), item.runs());
	}
}
