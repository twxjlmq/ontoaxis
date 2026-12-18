package io.ontoaxis.dataconnection.vo;

import io.ontoaxis.dataconnection.entity.ApiEndpointPageMode;
import io.ontoaxis.dataconnection.dto.ApiEndpointPaginationDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * GET 接口的自动分页规则。
 *
 * @param mode 分页方式
 * @param positionParam 页号、偏移量或游标的查询参数名
 * @param sizeParam 每页条数的查询参数名
 * @param start 起始页号或偏移量，游标模式为零
 * @param pageSize 每页条数，范围 1 到 1000
 * @param maxPages 最大请求页数，范围 1 到 100，含终止空页
 * @param nextCursorPath 下一游标的 JSON Pointer，仅游标模式必填，其他模式用空串
 * @param hasMorePath 是否有下一页的布尔值 JSON Pointer，留空按空页或游标结束
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "GET 接口的自动分页规则")
public record ApiEndpointPaginationVO(
		@Schema(description = "分页方式", requiredMode = Schema.RequiredMode.REQUIRED) @NotNull ApiEndpointPageMode mode,
		@Schema(description = "页号、偏移量或游标的查询参数名",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String positionParam,
		@Schema(description = "每页条数的查询参数名",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String sizeParam,
		@Schema(description = "起始页号或偏移量，游标模式为零",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(0) @Max(1000000000) Integer start,
		@Schema(description = "每页条数，范围 1 到 1000",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(1) @Max(1000) Integer pageSize,
		@Schema(description = "最大请求页数，范围 1 到 100，含终止空页",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Min(1) @Max(100) Integer maxPages,
		@Schema(description = "下一游标的 JSON Pointer，仅游标模式必填，其他模式用空串",
				nullable = true) @Size(max = 256) String nextCursorPath,
		@Schema(description = "是否有下一页的布尔值 JSON Pointer，留空按空页或游标结束",
				nullable = true) @Size(max = 256) String hasMorePath) {
	/**
	 * 将可缺省的路径统一为空串。
	 * @return 用于保存和执行的规则
	 */
	public ApiEndpointPaginationDTO toDTO() {
		return new ApiEndpointPaginationDTO(mode, positionParam, sizeParam, start, pageSize, maxPages,
				nextCursorPath == null ? "" : nextCursorPath, hasMorePath == null ? "" : hasMorePath);
	}

	/**
	 * 回显已配置的分页设置，原有单页配置保持为空。
	 * @param rules 已保存规则，可为空
	 * @return 页面可编辑配置，未分页时为空
	 */
	public static ApiEndpointPaginationVO fromDTO(ApiEndpointPaginationDTO rules) {
		if (rules == null)
			return null;
		return new ApiEndpointPaginationVO(rules.mode(), rules.positionParam(), rules.sizeParam(), rules.start(),
				rules.pageSize(), rules.maxPages(), rules.nextCursorPath(), rules.hasMorePath());
	}
}
