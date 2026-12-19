package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.mcp.McpToolCatalog;
import io.ontoaxis.aip.integration.mcp.ObjectTools;
import io.ontoaxis.aip.integration.mcp.LinkTools;
import io.ontoaxis.aip.integration.mcp.FunctionTools;
import io.ontoaxis.aip.integration.mcp.ActionTools;
import io.ontoaxis.aip.integration.mcp.KnowledgeTools;

/**
 * 从实际工具声明构建用例目录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class TestTools {

	private final McpToolCatalog catalog;

	TestTools(McpToolService operations, McpDiscoveryService discovery) {
		catalog = new McpToolCatalog(List.of(new ObjectTools(operations, discovery),
				new LinkTools(operations, discovery), new FunctionTools(operations, discovery),
				new ActionTools(operations, discovery), new KnowledgeTools(operations, discovery)));
	}

	Object call(AuthenticatedIdentity actor, String name, Map<String, Object> args) {
		return call(actor, name, args, null);
	}

	Object call(AuthenticatedIdentity actor, String name, Map<String, Object> args, Set<String> resources) {
		return catalog.find(name).execute(actor, args, resources);
	}

}
