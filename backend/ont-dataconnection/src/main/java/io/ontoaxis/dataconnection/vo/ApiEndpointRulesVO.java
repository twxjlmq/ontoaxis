package io.ontoaxis.dataconnection.vo;

import java.util.Map;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import io.ontoaxis.dataconnection.dto.ApiEndpointRulesDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 请求和提取规则。
 *
 * @param query 非敏感查询参数
 * @param body POST 请求 JSON，GET 使用空串
 * @param recordsPath 结果集 JSON Pointer，空串表示根
 * @param fields 输出名称到单条记录 JSON Pointer 的映射
 * @param pagination 自动分页设置，省略或为空时执行单次请求
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "请求和提取规则")
public record ApiEndpointRulesVO(
		@Schema(description = "非敏感查询参数",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 20) Map<String, String> query,
		@Schema(description = "POST 请求 JSON，GET 使用空串",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 16384) String body,
		@Schema(description = "结果集 JSON Pointer，空串表示根",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 256) String recordsPath,
		@Schema(description = "输出名称到单条记录 JSON Pointer 的映射",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 50) Map<String, String> fields,
		@jakarta.validation.Valid @Schema(description = "自动分页设置，空表示单次请求",
				nullable = true) ApiEndpointPaginationVO pagination) {
	/**
	 * 转为服务层规则。
	 * @return 请求与映射参数
	 */
	public ApiEndpointRulesDTO toDTO() {
		return new ApiEndpointRulesDTO(query, body, recordsPath, fields,
				pagination == null ? null : pagination.toDTO());
	}

	@Override
	public String toString() {
		return "ApiEndpoint[redacted]";
	}
}
