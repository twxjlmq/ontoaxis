package io.ontoaxis.dataset.vo;

import io.ontoaxis.pipeline.dto.FlowFieldDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 输出列结构。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "输出列结构")
public record DatasetOutputVO(@Schema(description = "输出列名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "输出类型", requiredMode = Schema.RequiredMode.REQUIRED) String type,
		@Schema(description = "字段来源", requiredMode = Schema.RequiredMode.REQUIRED) String origin) {
	/** 仅返回展示所需的字段。 */
	public static DatasetOutputVO from(FlowFieldDTO item) {
		return new DatasetOutputVO(item.name(), item.type(), item.origin());
	}
}
