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
import static io.ontoaxis.aip.integration.mcp.ToolSchema.CATALOG;

/**
 * 知识检索和正式词条读取的 MCP 工具定义与调用绑定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class KnowledgeTools implements McpToolProvider {

	private static final Set<String> PERMISSIONS = Set.of("wiki:article:read");

	private static final List<McpResource> KNOWLEDGE_LIST = List.of(new McpResource("KNOWLEDGE", "", ""));

	private static final List<McpResource> KNOWLEDGE = List.of(new McpResource("KNOWLEDGE", "id", "release"));

	private final McpToolService operations;

	private final McpDiscoveryService discovery;

	/**
	 * @param operations 参数校验及业务调用
	 * @param discovery 授权范围内的目录和查询
	 */
	public KnowledgeTools(McpToolService operations, McpDiscoveryService discovery) {
		this.operations = operations;
		this.discovery = discovery;
	}

	@Override
	public List<McpTool> tools() {
		return List.of(
				new McpTool("search_knowledge", "按标题查找当前有效知识条目", CATALOG, List.of("query"), PERMISSIONS, KNOWLEDGE_LIST,
						discovery::knowledge),
				new McpTool("read_knowledge", "读取当前有效的指定知识发布版本", Map.of("id", ID, "release", VERSION),
						List.of("id", "release"), PERMISSIONS, KNOWLEDGE,
						(actor, args, resources) -> operations.knowledge(actor, args)));
	}

}
