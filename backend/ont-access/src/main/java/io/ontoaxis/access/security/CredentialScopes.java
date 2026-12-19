package io.ontoaxis.access.security;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;

/**
 * 只允许外部接口明确支持的功能，始终与当前业务授权取交集。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class CredentialScopes {

	private static final Map<String, String> LABELS = Map.ofEntries(Map.entry("system:dictionary:read", "读取启用的字典项"),
			Map.entry("system:operation-type:read", "读取启用的操作类型"), Map.entry("object:type:read", "查看对象类型"),
			Map.entry("object:instance:read", "查看对象实例"), Map.entry("object:link:read", "查看对象关联"),
			Map.entry("logic:function:read", "查看函数"), Map.entry("logic:function:execute", "执行只读函数"),
			Map.entry("object:action:read", "查看动作类型"), Map.entry("object:action:execute", "预检动作（不执行）"),
			Map.entry("mcp:action:execute", "发起动作（需本人确认）"), Map.entry("wiki:article:read", "查看知识词条"));

	private static final Set<String> MACHINE_CODES = LABELS.keySet()
		.stream()
		.filter(code -> !Set.of("object:action:execute", "mcp:action:execute").contains(code))
		.collect(Collectors.toUnmodifiableSet());

	/** 无实例。 */
	private CredentialScopes() {
	}

	/**
	 * @return 机器应用允许的范围，动作预检与确认请求须由个人主体发起
	 */
	public static Set<String> machineCodes() {
		return MACHINE_CODES;
	}

	/**
	 * @param requested 登记或重新启用时指定的机器范围
	 * @param permissions 机器角色当前拥有的权限
	 * @return 排除个人专属能力后校验通过的范围
	 */
	public static String encodeMachine(Set<String> requested, Set<String> permissions) {
		return encode(requested, permissions.stream().filter(MACHINE_CODES::contains).collect(Collectors.toSet()));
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
