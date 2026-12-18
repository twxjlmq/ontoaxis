package io.ontoaxis.object.vo;

import java.util.List;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import io.ontoaxis.core.pagination.PageRequest;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 按类型查询对象实例。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "按类型查询对象实例")
public record ObjectQueryVO(
		@NotNull @Size(max = 128) @Schema(description = "搜索关键字",
				requiredMode = Schema.RequiredMode.REQUIRED) String search,
		@NotNull @Size(max = 10) @Schema(description = "同时满足的属性条件",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid ObjectFilterVO> filters,
		@NotNull @Size(max = 64) @Schema(description = "排序属性，为空按更新时间",
				requiredMode = Schema.RequiredMode.REQUIRED) String sort,
		@Schema(description = "是否倒序", requiredMode = Schema.RequiredMode.REQUIRED) boolean descending,
		@Min(1) @Max(PageRequest.MAX_PAGE) @Schema(description = "页码",
				requiredMode = Schema.RequiredMode.REQUIRED) int page,
		@Min(1) @Max(PageRequest.MAX_PAGE_SIZE) @Schema(description = "每页行数",
				requiredMode = Schema.RequiredMode.REQUIRED) int pageSize,
		@Size(max = 31) @Schema(description = "先对同类型对象做集合运算，再应用主查询条件并分页",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<@NotNull @Valid ObjectSetStepVO> expression,
		@Size(max = 128) @Schema(description = "在当前集合中进一步搜索",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) String keyword) {

	/**
	 * 将分页与条件交给同一次查询。
	 * @return 查询服务接收的条件
	 */
	public ObjectQueryDTO toDTO() {
		return new ObjectQueryDTO(search, filters.stream().map(ObjectFilterVO::toDTO).toList(), sort, descending, page,
				pageSize, expression == null ? List.of() : expression.stream().map(ObjectSetStepVO::toDTO).toList(),
				keyword == null ? "" : keyword);
	}

}
