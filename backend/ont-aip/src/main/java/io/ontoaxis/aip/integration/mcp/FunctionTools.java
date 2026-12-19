package io.ontoaxis.aip.integration.mcp;

import java.util.List;
import java.util.Set;
import java.util.Map;
import io.ontoaxis.mcp.McpTool;
import io.ontoaxis.mcp.McpToolProvider;
import io.ontoaxis.aip.service.impl.McpToolService;
import io.ontoaxis.aip.service.impl.McpDiscoveryService;
import org.springframework.stereotype.Component;

import io.ontoaxis.mcp.McpResource;
import static io.ontoaxis.aip.integration.mcp.ToolSchema.ID;
import static io.ontoaxis.aip.integration.mcp.ToolSchema.VERSION;
import static io.ontoaxis.aip.integration.mcp.ToolSchema.VALUES;
import static io.ontoaxis.aip.integration.mcp.ToolSchema.CATALOG;

/**
 * 已发布的标量函数的 MCP 工具定义与调用绑定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class FunctionTools implements McpToolProvider {

	private static final Set<String> PERMISSIONS = Set.of("logic:function:read", "logic:function:execute");

	private static final List<McpResource> FUNCTION_LIST = List.of(new McpResource("FUNCTION", "", ""));

	private static final List<McpResource> FUNCTION = List.of(new McpResource("FUNCTION", "functionId", "version"));

	private final McpToolService operations;

	private final McpDiscoveryService discovery;

	/**
	 * @param operations 参数校验及业务调用
	 * @param discovery 授权范围内的目录和查询
	 */
	public FunctionTools(McpToolService operations, McpDiscoveryService discovery) {
		this.operations = operations;
		this.discovery = discovery;
	}

	@Override
	public List<McpTool> tools() {
		return List.of(
				new McpTool("list_functions", "查找可执行的只读标量函数", CATALOG, List.of(), PERMISSIONS, FUNCTION_LIST,
						discovery::functions),
				new McpTool("describe_function", "查看函数发布版本的参数和返回类型", Map.of("functionId", ID, "version", VERSION),
						List.of("functionId", "version"), PERMISSIONS, FUNCTION, discovery::function),
				new McpTool("run_function", "使用文本参数运行已发布的只读标量函数",
						Map.of("functionId", ID, "version", VERSION, "inputs", VALUES),
						List.of("functionId", "version", "inputs"), PERMISSIONS, FUNCTION,
						(actor, args, resources) -> operations.function(actor, args)));
	}

}
