package io.ontoaxis.core.dto;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

/**
 * 承载一次可信身份授权读取的有效角色、权限和配置范围；不包含上游实时成员事实。
 *
 * @param identity 有效授权所属可信身份
 * @param roles 有效角色编码
 * @param permissions 有效且已声明的权限编码
 * @param scopes 按权限关联的范围定义
 * @param targets 按角色关联的自定义目标配置快照
 * @author 乌草坡
 * @since 0.1.0
 */
public record EffectiveAuthorizationDTO(AuthenticatedIdentity identity, Set<String> roles, Set<String> permissions,
		Map<String, List<RoleDataScopeDTO>> scopes, Map<String, RoleDataScopeTargetsDTO> targets) {
	/** 复制集合，保证有效授权在同一请求内保持一致。 */
	public EffectiveAuthorizationDTO {
		roles = Set.copyOf(roles);
		permissions = Set.copyOf(permissions);
		scopes = scopes.entrySet()
			.stream()
			.collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> List.copyOf(e.getValue())));
		targets = Map.copyOf(targets);
	}
}
