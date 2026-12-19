package io.ontoaxis.aip.vo;

import io.ontoaxis.aip.dto.ResourceUsageDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 血缘图中单个授权执行资源的模型用量。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ResourceUsageVO(@Schema(description = "资源类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "资源标识", requiredMode = Schema.RequiredMode.REQUIRED) String resourceId,
		@Schema(description = "直接请求数", requiredMode = Schema.RequiredMode.REQUIRED) long calls,
		@Schema(description = "完整上报次数", requiredMode = Schema.RequiredMode.REQUIRED) long reported,
		@Schema(description = "已报告 Token", requiredMode = Schema.RequiredMode.REQUIRED) long tokens) {
	/**
	 * @param item 单个资源用量
	 * @return 公开统计
	 */
	static ResourceUsageVO from(ResourceUsageDTO item) {
		return new ResourceUsageVO(item.kind(), item.resourceId(), item.calls(), item.reported(), item.tokens());
	}
}
