package io.ontoaxis.platform.dto;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;

/**
 * 承载一次可信身份授权读取的有效角色、权限和配置范围；不包含上游实时成员事实。
 *
 * @param identity 快照所属可信身份
 * @param roles 有效角色编码
 * @param permissions 有效且已声明的权限编码
 * @param scopes 按权限关联的范围定义
 * @param targets 按角色关联的自定义目标配置快照
 * @author 乌草坡
 * @since 0.1.0
 */
public record AuthorizationSnapshotDTO(AuthenticatedIdentity identity, Set<String> roles, Set<String> permissions,
		Map<String, List<RoleDataScopeDTO>> scopes, Map<String, RoleDataScopeTargetsDTO> targets) {
	/** 复制集合，防止调用方修改请求快照。 */
	public AuthorizationSnapshotDTO {
		roles = Set.copyOf(roles);
		permissions = Set.copyOf(permissions);
		scopes = scopes.entrySet()
			.stream()
			.collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> List.copyOf(e.getValue())));
		targets = Map.copyOf(targets);
	}
}
