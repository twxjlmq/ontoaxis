package io.ontoaxis.access.dto;

import java.util.Set;
import java.util.List;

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
public record MachineMcpDTO(long version, Set<String> tools, Set<String> resources, Set<String> availableTools,
		List<MachineMcpCallDTO> calls) {
}
