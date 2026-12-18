package io.ontoaxis.pipeline.vo;

import java.util.List;

import jakarta.validation.constraints.NotNull;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.pipeline.dto.FlowDetailDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 管道详情。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "管道详情")
public record FlowDetailVO(@Schema(description = "管道标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "说明", requiredMode = Schema.RequiredMode.REQUIRED) String description,
		@Schema(description = "保存版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "最新部署版本，未部署为零", requiredMode = Schema.RequiredMode.REQUIRED) long publishedVersion,
		@Schema(description = "规则节点", requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull FlowNodeVO> nodes,
		@Schema(description = "记录审计信息", nullable = true) RecordAuditDTO audit) {
	/**
	 * @param row 服务结果
	 * @return 向当前用户展示的内容
	 */
	public static FlowDetailVO fromDTO(FlowDetailDTO row) {
		return new FlowDetailVO(row.id(), row.name(), row.description(), row.version(), row.publishedVersion(),
				row.nodes() == null ? null : row.nodes().stream().map(FlowNodeVO::fromDTO).toList(), row.audit());
	}
}
