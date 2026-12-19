package io.ontoaxis.object.vo;

import java.util.List;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.ontoaxis.core.pagination.PageRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.object.dto.GraphQueryDTO;

/**
 * 限定一至三跳关联类型与方向的查询。
 *
 * @param startId 起点对象标识
 * @param linkTypeIds 按行走顺序指定的关联类型
 * @param reverse 每一跳是否反向
 * @param page 页码，从一开始
 * @param pageSize 每页数量
 * @param search 可见终点标题关键词
 * @param targetId 精确终点对象标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "限定一至三跳关联类型与方向的查询")
public record GraphQueryVO(
		@NotNull @Size(min = 36, max = 36) @Schema(description = "起点对象标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String startId,
		@NotNull @Size(min = 1, max = 3) @Schema(description = "按行走顺序指定的一至三个关联类型",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Size(min = 36,
						max = 36) String> linkTypeIds,
		@NotNull @Size(min = 1, max = 3) @Schema(description = "每一跳是否反向",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull Boolean> reverse,
		@Min(1) @Max(PageRequest.MAX_PAGE) @Schema(description = "页码，从一开始",
				requiredMode = Schema.RequiredMode.REQUIRED) int page,
		@Min(1) @Max(PageRequest.MAX_PAGE_SIZE) @Schema(description = "每页数量",
				requiredMode = Schema.RequiredMode.REQUIRED) int pageSize,
		@Size(max = 128) @Schema(description = "可见终点标题关键词，忽略大小写",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String search,
		@Size(max = 36) @Schema(description = "精确终点对象 UUID",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String targetId) {
	/**
	 * @return 校验后的查询条件
	 */
	public GraphQueryDTO toDTO() {
		return new GraphQueryDTO(startId, linkTypeIds, reverse, page, pageSize, search, targetId);
	}
}
