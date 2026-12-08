package io.ontoaxis.platform.security.context;

import io.ontoaxis.platform.dto.CheckedEntryDTO;

/**
 * 仅向Controller提供本次已检查入口的只读结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface CheckedEntryContext {

	/**
	 * 获取本次拦截结果，缺少入口上下文时拒绝。
	 * @return 本次入口的可信结果
	 */
	CheckedEntryDTO current();

	/**
	 * 获取与请求目标匹配的拦截结果。
	 * @param targetId 当前Controller操作目标
	 * @return 目标匹配的入口结果
	 */
	default CheckedEntryDTO currentFor(String targetId) {
		CheckedEntryDTO entry = current();
		if (!sameTarget(targetId, entry.targetId())) {
			throw new IllegalStateException("入口目标上下文不匹配");
		}
		return entry;
	}

	private static boolean sameTarget(String left, String right) {
		if (java.util.Objects.equals(left, right)) {
			return true;
		}
		try {
			return java.util.UUID.fromString(left).equals(java.util.UUID.fromString(right));
		}
		catch (RuntimeException exception) {
			return false;
		}
	}

}
