package io.ontoaxis.access.security.permission;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;

/**
 * 复用入口策略中的权限集合形状校验及委派上限判断，无状态且不读取身份。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
abstract class PermissionDelegationUtils {

	/** 禁止实例化纯校验工具。 */
	private PermissionDelegationUtils() {
	}

	/**
	 * 校验提交的权限集合并去重。
	 * @param codes 有界权限列表
	 * @return 已验证权限集合
	 */
	static Set<String> validatedCodes(List<String> codes) {
		if (codes == null || codes.size() > 500
				|| codes.stream().anyMatch(code -> code == null || code.isBlank() || code.length() > 128)) {
			throw new BusinessException(400, "INVALID_PERMISSION_CODES", "权限列表不合法");
		}
		return new HashSet<>(codes);
	}

}
