package io.ontoaxis.mcp;

import java.util.Map;
import java.util.Set;

/**
 * 应用必须获准的资源类别和参数绑定。目录检索不指定标识字段，仍由业务查询在分页前限制允许的资源。
 *
 * @param kind 资源类别，不含分隔符
 * @param idField 标识字段，目录使用空串
 * @param versionField 固定版本字段，不分版本使用空串
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpResource(String kind, String idField, String versionField) {
	public McpResource {
		if (!kind.matches("[A-Z][A-Z0-9_]*") || idField.isEmpty() && !versionField.isEmpty())
			throw new IllegalArgumentException("资源绑定定义无效");
	}

	/**
	 * @return 是否至少具备一项该类资源
	 */
	public boolean visible(Set<String> resources) {
		return resources.stream().anyMatch(key -> key.startsWith(kind + ":"));
	}

	/**
	 * @return 当前参数对应的精确资源是否获准
	 */
	public boolean permits(Set<String> resources, Map<String, Object> args) {
		if (idField.isEmpty())
			return visible(resources);
		if (!(args.get(idField) instanceof String id))
			return false;
		String key = kind + ":" + id;
		if (!versionField.isEmpty())
			key += ":" + args.get(versionField);
		return resources.contains(key);
	}
}
