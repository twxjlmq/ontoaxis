package io.ontoaxis.app.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 当前图节点的查看资格。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "当前图节点的查看资格")
public record LineageNodeAccessVO(
		@Schema(description = "资源类型", requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Schema(description = "资源标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "VISIBLE、BLOCKED 或 UNKNOWN", requiredMode = Schema.RequiredMode.REQUIRED) String access,
		@Schema(description = "可见性说明", requiredMode = Schema.RequiredMode.REQUIRED) String reason) {
}
