package io.ontoaxis.app.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 当前可见的工作流血缘。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "当前可见的工作流血缘")
public record LineageGraphVO(
		@Schema(description = "可见资源", requiredMode = Schema.RequiredMode.REQUIRED) List<LineageNodeVO> nodes,
		@Schema(description = "是否达到展示上限", requiredMode = Schema.RequiredMode.REQUIRED) boolean truncated,
		@Schema(description = "区分身份源和主体的个人工作区标识") String viewerKey) {
}
