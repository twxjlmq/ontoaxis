package io.ontoaxis.aip.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.ontoaxis.core.pagination.PageRequest;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按关联类型查询当前有效关系，可选一端对象缩小范围。
 *
 * @param objectId 任一端的对象标识，空串为不限定
 * @param page 页码
 * @param pageSize 每页数量
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "查询当前有效关系")
public record ChatLinksVO(
		@NotNull @Size(max = 36) @Schema(description = "任一端对象标识，空串为不限",
				requiredMode = Schema.RequiredMode.REQUIRED) String objectId,
		@Min(1) @Max(PageRequest.MAX_PAGE) @Schema(description = "页码",
				requiredMode = Schema.RequiredMode.REQUIRED) int page,
		@Min(1) @Max(20) @Schema(description = "每页数量", requiredMode = Schema.RequiredMode.REQUIRED) int pageSize) {
}
