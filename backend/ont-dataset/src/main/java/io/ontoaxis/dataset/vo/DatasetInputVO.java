package io.ontoaxis.dataset.vo;

import io.ontoaxis.pipeline.dto.FlowInputDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 原始表依赖。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "原始表依赖")
public record DatasetInputVO(
		@Schema(description = "数据源标识", requiredMode = Schema.RequiredMode.REQUIRED) String sourceId,
		@Schema(description = "原始表标识", requiredMode = Schema.RequiredMode.REQUIRED) String tableId,
		@Schema(description = "数据源版本", requiredMode = Schema.RequiredMode.REQUIRED) long sourceVersion,
		@Schema(description = "结构指纹", requiredMode = Schema.RequiredMode.REQUIRED) String fingerprint) {
	/** 仅返回展示所需的字段。 */
	public static DatasetInputVO from(FlowInputDTO item) {
		return new DatasetInputVO(item.sourceId(), item.tableId(), item.sourceVersion(), item.fingerprint());
	}
}
