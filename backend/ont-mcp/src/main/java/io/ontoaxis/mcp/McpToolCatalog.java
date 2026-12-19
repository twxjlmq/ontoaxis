package io.ontoaxis.mcp;

import java.util.List;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.stream.Collectors;
import io.ontoaxis.access.security.CredentialScopes;
import io.ontoaxis.access.security.McpToolPermissions;
import org.springframework.stereotype.Component;

/**
 * 同一目录供凭据管理、协议发现和执行授权使用，拒绝重名覆盖。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class McpToolCatalog implements McpToolPermissions {

	private final Map<String, McpTool> entries;

	private static final Pattern RESOURCE = Pattern
		.compile("([A-Z][A-Z0-9_]*):[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}(:[1-9][0-9]{0,17})?");

	private final Map<String, Boolean> versioned;

	/**
	 * @param providers 业务模块提供的静态工具清单
	 */
	public McpToolCatalog(List<McpToolProvider> providers) {
		var tools = new LinkedHashMap<String, McpTool>();
		for (var provider : providers)
			for (var tool : provider.tools())
				if (tools.putIfAbsent(tool.name(), tool) != null)
					throw new IllegalArgumentException("MCP 工具名称重复 " + tool.name());
		entries = Collections.unmodifiableMap(tools);
		// 仅按类别过滤目录的声明不决定发布版本格式，由精确资源绑定指定。
		var formats = new LinkedHashMap<String, Boolean>();
		for (var tool : tools.values()) {
			for (var resource : tool.resources()) {
				if (resource.idField().isEmpty())
					continue;
				boolean needsVersion = !resource.versionField().isEmpty();
				var previous = formats.putIfAbsent(resource.kind(), needsVersion);
				if (previous != null && previous != needsVersion)
					throw new IllegalArgumentException("MCP 资源版本定义冲突 " + resource.kind());
			}
		}
		versioned = Map.copyOf(formats);
	}

	/**
	 * @return 启动时注册的工具，仅用于构建服务端协议目录
	 */
	public List<McpTool> tools() {
		return List.copyOf(entries.values());
	}

	/**
	 * @return 注册项，未知工具返回空值
	 */
	public McpTool find(String name) {
		return entries.get(name);
	}

	@Override
	public boolean validResource(String key) {
		if (key == null)
			return false;
		var resource = RESOURCE.matcher(key);
		return resource.matches()
				&& Boolean.valueOf(resource.group(2) != null).equals(versioned.get(resource.group(1)));
	}

	@Override
	public boolean supports(String scope, Set<String> scopes) {
		return entries.values()
			.stream()
			.anyMatch(tool -> tool.permissions().contains(scope) && scopes.containsAll(tool.permissions()));
	}

	/**
	 * @return 指定工具需要的全部权限，未知工具返回空集。
	 */
	public Set<String> required(String name) {
		var tool = find(name);
		return tool == null ? Set.of() : tool.permissions();
	}

	@Override
	public Set<String> available(Set<String> scopes) {
		return entries.values()
			.stream()
			.filter(tool -> !tool.resources().isEmpty()
					&& CredentialScopes.machineCodes().containsAll(tool.permissions())
					&& scopes.containsAll(tool.permissions()))
			.map(McpTool::name)
			.collect(Collectors.toUnmodifiableSet());
	}

}
