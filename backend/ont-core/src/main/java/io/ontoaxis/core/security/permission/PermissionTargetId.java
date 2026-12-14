package io.ontoaxis.core.security.permission;

import java.util.Objects;
import java.util.UUID;

/**
 * 统一资源授权和授权结果复用时的目标标识比较规则。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class PermissionTargetId {

	private PermissionTargetId() {
	}

	/**
	 * 普通标识区分大小写，UUID 按解析后的值比较，两个空标识表示均无目标。
	 * @param requestedId 请求指定的目标标识
	 * @param actualId 从资源数据或授权元数据中取得的目标标识
	 * @return 字符串相同或表示同一个 UUID 时返回 true
	 */
	public static boolean matches(String requestedId, String actualId) {
		if (Objects.equals(requestedId, actualId)) {
			return true;
		}
		if (requestedId == null || actualId == null) {
			return false;
		}
		try {
			return UUID.fromString(requestedId).equals(UUID.fromString(actualId));
		}
		catch (IllegalArgumentException exception) {
			return false;
		}
	}

}
