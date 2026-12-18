package io.ontoaxis.object.vo;

import java.time.Instant;
import java.util.List;

import io.ontoaxis.object.dto.ObjectMappingPreviewDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 映射试跑结果，样例行不落盘。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "映射试跑结果，样例行不落盘")
public record ObjectMappingPreviewVO(
		@Schema(description = "映射后属性 API 名称", requiredMode = Schema.RequiredMode.REQUIRED) List<String> fields,
		@Schema(description = "按属性顺序排列的样例，单元格可为空值",
				requiredMode = Schema.RequiredMode.REQUIRED) List<List<String>> rows,
		@Schema(description = "映射和质量问题", requiredMode = Schema.RequiredMode.REQUIRED) List<String> issues,
		@Schema(description = "是否截断", requiredMode = Schema.RequiredMode.REQUIRED) boolean truncated,
		@Schema(description = "读取时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant readAt,
		@Schema(description = "生成的JSON结构定义", requiredMode = Schema.RequiredMode.REQUIRED) String schema) {

	/** 将业务定义转换为对外视图。 */
	public static ObjectMappingPreviewVO from(ObjectMappingPreviewDTO value) {
		return new ObjectMappingPreviewVO(value.fields(), value.rows(), value.issues(), value.truncated(),
				value.readAt(), value.schema());
	}

}
