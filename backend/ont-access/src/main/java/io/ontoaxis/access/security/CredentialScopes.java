package io.ontoaxis.access.security;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;

/**
 * 只允许外部只读接口明确支持的功能，始终与当前业务授权取交集。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class CredentialScopes {

	private static final Map<String, String> LABELS = Map.of("system:dictionary:read", "读取启用的字典项",
			"system:operation-type:read", "读取启用的操作类型");

	/** 无实例。 */
	private CredentialScopes() {
	}

	/**
	 * @return 外部接口支持的全部权限编码，仅用于读取候选角色
	 */
	public static Set<String> supportedCodes() {
		return LABELS.keySet();
	}

	/**
	 * 查询调用者可委派的受支持范围。
	 * @param permissions 当前业务权限
	 * @return 范围编码及名称
	 */
	public static Map<String, String> options(Set<String> permissions) {
		return LABELS.entrySet()
			.stream()
			.filter(entry -> permissions.contains(entry.getKey()))
			.collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
	}

	/**
	 * 验证范围并规范为有序集合，拒绝静默提权或扩大范围。
	 * @param requested 指定范围
	 * @param permissions 当前业务权限
	 * @return 存储值
	 */
	public static String encode(Set<String> requested, Set<String> permissions) {
		if (requested == null || requested.isEmpty() || !options(permissions).keySet().containsAll(requested))
			throw new BusinessException(403, "INVALID_CREDENTIAL_SCOPE", "请选择当前允许的访问范围");
		return String.join(",", new TreeSet<>(requested));
	}

	/**
	 * 收窄有效权限及对应数据范围，外部身份不携带任何管理角色标志。
	 * @param current 实时授权
	 * @param requested 令牌或应用的限定范围
	 * @return 限定后的授权快照
	 */
	public static EffectiveAuthorizationDTO restrict(EffectiveAuthorizationDTO current, Set<String> requested) {
		Set<String> allowed = new TreeSet<>(options(current.permissions()).keySet());
		allowed.retainAll(requested);
		return new EffectiveAuthorizationDTO(current.identity(), Set.of(), allowed,
				current.scopes()
					.entrySet()
					.stream()
					.filter(entry -> allowed.contains(entry.getKey()))
					.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)),
				current.targets());
	}

}
