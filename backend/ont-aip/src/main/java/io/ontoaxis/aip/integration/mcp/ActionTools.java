package io.ontoaxis.aip.integration.mcp;

import java.util.List;
import java.util.Set;
import java.util.Map;
import io.ontoaxis.mcp.McpTool;
import io.ontoaxis.mcp.McpResource;
import io.ontoaxis.mcp.McpToolProvider;
import io.ontoaxis.aip.service.impl.McpToolService;
import io.ontoaxis.aip.service.impl.McpDiscoveryService;
import org.springframework.stereotype.Component;

import static io.ontoaxis.aip.integration.mcp.ToolSchema.ID;
import static io.ontoaxis.aip.integration.mcp.ToolSchema.VERSION;
import static io.ontoaxis.aip.integration.mcp.ToolSchema.CATALOG;
import static io.ontoaxis.aip.integration.mcp.ToolSchema.ACTION;

/**
 * 动作目录、预检及本人确认的 MCP 工具定义与调用绑定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class ActionTools implements McpToolProvider {

	private static final Set<String> PERMISSIONS = Set.of("object:type:read", "object:instance:read",
			"object:link:read", "object:action:read", "object:action:execute");

	/** 申请和本人确认时均需核验的动作委派权限。 */
	public static final Set<String> EXECUTE = Set.of("object:type:read", "object:instance:read", "object:link:read",
			"object:action:read", "object:action:execute", "mcp:action:execute");

	private static final List<McpResource> PERSONAL = List.of();

	private final McpToolService operations;

	private final McpDiscoveryService discovery;

	/**
	 * @param operations 参数校验及业务调用
	 * @param discovery 授权范围内的目录和查询
	 */
	public ActionTools(McpToolService operations, McpDiscoveryService discovery) {
		this.operations = operations;
		this.discovery = discovery;
	}

	@Override
	public List<McpTool> tools() {
		var submit = new java.util.HashMap<>(ACTION);
		submit.put("requestId", ID);
		return List.of(
				new McpTool("list_action_types", "查找可预检的动作类型", CATALOG, List.of(), PERMISSIONS, PERSONAL,
						(actor, args, resources) -> discovery.actions(actor, args)),
				new McpTool("describe_action_type", "查看动作发布版本的参数和对象类型", Map.of("actionId", ID, "version", VERSION),
						List.of("actionId", "version"), PERMISSIONS, PERSONAL,
						(actor, args, resources) -> discovery.action(actor, args)),
				new McpTool("preview_action", "核对动作参数及预期影响。标识与版本成对提供，不写入对象。", ACTION,
						List.of("actionId", "version", "values"), PERMISSIONS, PERSONAL,
						(actor, args, resources) -> operations.preview(actor, args)),
				new McpTool("execute_action", "申请执行动作，须本人在个人中心确认，之后仍按动作要求审批。重试必须沿用原 requestId 和参数。", submit,
						List.of("actionId", "version", "values", "requestId"), EXECUTE, PERSONAL,
						(actor, args, resources) -> operations.submit(actor, args)));
	}

}
