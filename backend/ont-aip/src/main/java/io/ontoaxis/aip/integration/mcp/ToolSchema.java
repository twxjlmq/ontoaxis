package io.ontoaxis.aip.integration.mcp;

import java.util.Map;

/**
 * 本体工具共用的参数类型与边界，业务服务仍核验实际输入。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ToolSchema {

	private ToolSchema() {
	}

	static final Map<String, Object> ID = Map.of("type", "string", "format", "uuid", "maxLength", 36);

	static final Map<String, Object> VERSION = Map.of("type", "integer", "minimum", 1);

	static final Map<String, Object> PAGE = Map.of("type", "integer", "minimum", 1, "maximum", 100000);

	static final Map<String, Object> VALUES = Map.of("type", "object", "maxProperties", 32, "additionalProperties",
			Map.of("type", "string", "maxLength", 2000));

	static final Map<String, Object> SEARCH = Map.of("type", "string", "maxLength", 128);

	static final Map<String, Object> CATALOG = Map.of("query", SEARCH, "page", PAGE);

	static final Map<String, Object> PROPERTY = Map.of("type", "string", "maxLength", 64);

	static final Map<String, Object> ACTION = Map.of("actionId", ID, "version", VERSION, "objectId", ID,
			"objectVersion", VERSION, "targetId", ID, "targetVersion", VERSION, "linkId", ID, "linkVersion", VERSION,
			"values", VALUES);

}
