package io.ontoaxis.access.vo;

import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.access.security.CredentialScopes;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 外部访问范围。
 *
 * @param code 权限编码
 * @param name 范围名称
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "外部访问范围")
public record CredentialScopeVO(@Schema(description = "权限编码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "范围名称", requiredMode = Schema.RequiredMode.REQUIRED) String name) {
	/**
	 * 只返回当前允许的范围。
	 * @param permissions 当前权限
	 * @return 可选范围
	 */
	public static List<CredentialScopeVO> options(Set<String> permissions) {
		return CredentialScopes.options(permissions)
			.entrySet()
			.stream()
			.sorted(Map.Entry.comparingByKey())
			.map(entry -> new CredentialScopeVO(entry.getKey(), entry.getValue()))
			.toList();
	}
}
