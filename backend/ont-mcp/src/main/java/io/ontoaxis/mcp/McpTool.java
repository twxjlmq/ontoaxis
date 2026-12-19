package io.ontoaxis.mcp;

import java.util.List;
import java.util.Map;
import java.util.Set;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 一个可发布工具，声明式绑定输入、功能权限、资源范围和实际处理方法。
 *
 * @param name 外部稳定标识
 * @param description 工具说明
 * @param fields 参数 JSON Schema
 * @param required 必填参数
 * @param permissions 凭据与当前主体均需具备的权限
 * @param resources 应用必须同时满足的资源约束，空列表表示仅允许个人令牌
 * @param handler 业务模块实现
 * @author 乌草坡
 * @since 0.1.0
 */
public record McpTool(String name, String description, Map<String, Object> fields, List<String> required,
		Set<String> permissions, List<McpResource> resources, Handler handler) {

	public McpTool {
		fields = Map.copyOf(fields);
		required = List.copyOf(required);
		permissions = Set.copyOf(permissions);
		resources = List.copyOf(resources);
		if (!name.matches("[a-z][a-z0-9_]{0,63}") || description.isBlank() || permissions.isEmpty()
				|| permissions.stream().anyMatch(String::isBlank) || !fields.keySet().containsAll(required)
				|| handler == null)
			throw new IllegalArgumentException("工具注册信息不完整");
		for (var resource : resources)
			if (!resource.idField().isEmpty() && !fields.containsKey(resource.idField())
					|| !resource.versionField().isEmpty() && !fields.containsKey(resource.versionField()))
				throw new IllegalArgumentException("资源绑定引用了未声明的参数");
	}

	/** 处理器仍需校验字段值和业务规则，不能直接信任参数内容。 */
	@FunctionalInterface
	public interface Handler {

		/**
		 * @return 可安全下发的结果，个人调用的应用资源清单为 null
		 */
		Object call(AuthenticatedIdentity actor, Map<String, Object> arguments, Set<String> resources);

	}

	/** 校验协议参数及资源后再进入具体业务。 */
	public Object execute(AuthenticatedIdentity actor, Map<String, Object> args, Set<String> grants) {
		if (args == null)
			throw new BusinessException(422, "MCP_INVALID_ARGUMENTS", "缺少工具参数");
		if (actor == null || grants != null
				&& (resources.isEmpty() || resources.stream().anyMatch(item -> !item.permits(grants, args))))
			throw new BusinessException(403, "MCP_DENIED", "当前凭据无权访问指定资源");
		if (!fields.keySet().containsAll(args.keySet()) || required.stream().anyMatch(field -> args.get(field) == null))
			throw new BusinessException(422, "MCP_INVALID_ARGUMENTS", "请核对工具参数");
		return handler.call(actor, args, grants);
	}
}
