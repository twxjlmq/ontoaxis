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
import static io.ontoaxis.aip.integration.mcp.ToolSchema.PAGE;

/**
 * 关联类型和相邻对象的 MCP 工具定义与调用绑定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class LinkTools implements McpToolProvider {

	private static final Set<String> PERMISSIONS = Set.of("object:type:read", "object:instance:read",
			"object:link:read");

	private static final List<McpResource> LINK_LIST = List.of(new McpResource("OBJECT", "typeId", ""),
			new McpResource("LINK", "", ""));

	private static final List<McpResource> LINK = List.of(new McpResource("LINK", "typeId", ""),
			new McpResource("OBJECT", "", ""));

	private final McpToolService operations;

	private final McpDiscoveryService discovery;

	/**
	 * @param operations 参数校验及业务调用
	 * @param discovery 授权范围内的目录和查询
	 */
	public LinkTools(McpToolService operations, McpDiscoveryService discovery) {
		this.operations = operations;
		this.discovery = discovery;
	}

	@Override
	public List<McpTool> tools() {
		return List.of(
				new McpTool("list_link_types", "按端点对象类型查找可用关联类型", Map.of("typeId", ID, "page", PAGE), List.of("typeId"),
						PERMISSIONS, LINK_LIST, discovery::links),
				new McpTool("query_links", "按关联类型与端点对象查询可见关联", Map.of("typeId", ID, "objectId", ID, "page", PAGE),
						List.of("typeId", "objectId"), PERMISSIONS, LINK,
						(actor, args, resources) -> operations.links(actor, args)),
				new McpTool("get_linked_objects", "按关联类型和起点对象读取对端对象",
						Map.of("typeId", ID, "objectId", ID, "page", PAGE), List.of("typeId", "objectId"), PERMISSIONS,
						LINK, discovery::related));
	}

}
