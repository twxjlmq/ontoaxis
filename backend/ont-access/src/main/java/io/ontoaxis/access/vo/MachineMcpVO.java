package io.ontoaxis.access.vo;

import java.util.Set;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 机器应用 MCP 授权。
 *
 * @param version 应用版本
 * @param tools 已授权工具
 * @param resources 已授权资源及版本
 * @param availableTools 当前凭据可委派的工具
 * @param calls 最近二十次调用
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "机器应用 MCP 授权")
public record MachineMcpVO(@Schema(description = "应用版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "已授权工具", requiredMode = Schema.RequiredMode.REQUIRED) Set<String> tools,
		@Schema(description = "已授权资源及版本", requiredMode = Schema.RequiredMode.REQUIRED) Set<String> resources,
		@Schema(description = "当前凭据可委派的工具", requiredMode = Schema.RequiredMode.REQUIRED) Set<String> availableTools,
		@Schema(description = "最近二十次调用", requiredMode = Schema.RequiredMode.REQUIRED) List<MachineMcpCallVO> calls) {
}
