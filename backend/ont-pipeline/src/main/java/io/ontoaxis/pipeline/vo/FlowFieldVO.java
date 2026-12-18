package io.ontoaxis.pipeline.vo;

import io.ontoaxis.pipeline.dto.FlowFieldDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 输出字段。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "输出字段")
public record FlowFieldVO(@Schema(description = "字段名", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "字段类型", requiredMode = Schema.RequiredMode.REQUIRED) String type,
		@Schema(description = "来源", requiredMode = Schema.RequiredMode.REQUIRED) String origin) {
	/**
	 * @param row 服务结果
	 * @return 向当前用户展示的内容
	 */
	public static FlowFieldVO fromDTO(FlowFieldDTO row) {
		return new FlowFieldVO(row.name(), row.type(), row.origin());
	}
}
