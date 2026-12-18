package io.ontoaxis.dataset.vo;

import io.ontoaxis.dataset.dto.DatasetQueryDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按指定版本读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "按指定版本读取")
public record DatasetQueryVO(@Schema(description = "定义版本", requiredMode = Schema.RequiredMode.REQUIRED) long revision,
		@Schema(description = "等值筛选字段", requiredMode = Schema.RequiredMode.REQUIRED) String field,
		@Schema(description = "匹配值", requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@Schema(description = "本次行数上限", requiredMode = Schema.RequiredMode.REQUIRED) int limit,
		@Schema(description = "读取标识", requiredMode = Schema.RequiredMode.REQUIRED) String requestId,
		@Schema(description = "需要重试的原运行标识", requiredMode = Schema.RequiredMode.REQUIRED) String retryOf,
		@Schema(description = "排除筛选值，默认仅保留筛选值") Boolean exclude, @Schema(description = "排序字段") String sortField,
		@Schema(description = "排序方向", allowableValues = {
				"ASC", "DESC" }) String sortDirection){
	/** 将受控输入转换为服务参数。 */
	public DatasetQueryDTO toDTO() {
		return new DatasetQueryDTO(revision, field, value, limit, requestId, retryOf, Boolean.TRUE.equals(exclude),
				sortField == null ? "" : sortField, sortDirection == null ? "" : sortDirection);
	}
}
