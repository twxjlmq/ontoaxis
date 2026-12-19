package io.ontoaxis.object.security;

import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 仅在可信的机器调用期间绑定应用和工具限定的对象类型，个人凭据与普通用户均不绑定。
 *
 * @param clientId 凭据核实的应用标识
 * @param typeIds 允许查询的对象类型，空集合拒绝全部类型
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectApplicationScope(String clientId, Set<UUID> typeIds) {

	private static final ScopedValue<ObjectApplicationScope> ACTIVE = ScopedValue.newInstance();

	/** 防止调用期间变更授权集合。 */
	public ObjectApplicationScope {
		if (clientId == null || clientId.isBlank())
			throw new IllegalArgumentException("应用标识不能为空");
		typeIds = Set.copyOf(typeIds);
	}

	/**
	 * @return 当前机器调用的访问范围，普通主体返回空值
	 */
	public static ObjectApplicationScope current() {
		return ACTIVE.isBound() ? ACTIVE.get() : null;
	}

	/** 在单次调用中生效，异常退出时也恢复原有范围。 */
	public static <T> T call(String clientId, Set<UUID> typeIds, Supplier<T> work) {
		if (ACTIVE.isBound())
			throw new IllegalStateException("不能替换当前应用访问范围");
		return ScopedValue.where(ACTIVE, new ObjectApplicationScope(clientId, typeIds)).call(work::get);
	}

}
