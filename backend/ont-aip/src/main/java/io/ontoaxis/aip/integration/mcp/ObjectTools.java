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
import static io.ontoaxis.aip.integration.mcp.ToolSchema.SEARCH;
import static io.ontoaxis.aip.integration.mcp.ToolSchema.CATALOG;
import static io.ontoaxis.aip.integration.mcp.ToolSchema.PROPERTY;

/**
 * 对象类型、对象查询和聚合的 MCP 工具定义与调用绑定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class ObjectTools implements McpToolProvider {

	private static final Set<String> PERMISSIONS = Set.of("object:type:read", "object:instance:read");

	private static final List<McpResource> OBJECT_LIST = List.of(new McpResource("OBJECT", "", ""));

	private static final List<McpResource> OBJECT = List.of(new McpResource("OBJECT", "typeId", ""));

	private final McpToolService operations;

	private final McpDiscoveryService discovery;

	/**
	 * @param operations 参数校验及业务调用
	 * @param discovery 授权范围内的目录和查询
	 */
	public ObjectTools(McpToolService operations, McpDiscoveryService discovery) {
		this.operations = operations;
		this.discovery = discovery;
	}

	@Override
	public List<McpTool> tools() {
		return List.of(
				new McpTool("list_object_types", "按名称或编码查找可浏览的对象类型，每页十项。将返回的 id 用作 typeId。", CATALOG, List.of(),
						PERMISSIONS, OBJECT_LIST, (actor, args, resources) -> operations.types(actor, args)),
				new McpTool("query_objects", "查询本人可见的对象，每页最多十项", Map.of("typeId", ID, "query", SEARCH, "page", PAGE),
						List.of("typeId"), PERMISSIONS, OBJECT,
						(actor, args, resources) -> operations.objects(actor, args)),
				new McpTool("describe_object_type", "按 typeId 分页列出可见属性编码、名称和数据类型，每页十项。",
						Map.of("typeId", ID, "page", PAGE), List.of("typeId"), PERMISSIONS, OBJECT,
						(actor, args, resources) -> operations.describe(actor, args)),
				new McpTool("get_object", "读取可见对象的详情和版本", Map.of("typeId", ID, "objectId", ID),
						List.of("typeId", "objectId"), PERMISSIONS, OBJECT, discovery::object),
				new McpTool("aggregate_objects", "统计可见对象。无分组时仅支持 COUNT，数值运算需指定分组和数值属性。",
						Map.of("typeId", ID, "operator",
								Map.of("type", "string", "enum", List.of("COUNT", "SUM", "AVG", "MIN", "MAX")),
								"dimensions", Map.of("type", "array", "items", PROPERTY, "maxItems", 2), "measure",
								PROPERTY, "query", SEARCH),
						List.of("typeId", "operator"), PERMISSIONS, OBJECT, discovery::aggregate));
	}

}
