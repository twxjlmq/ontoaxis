package io.ontoaxis.core.capability;

import java.util.regex.Pattern;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 声明模块拥有的稳定功能权限元数据，不接受管理页面创建任意权限。
 *
 * @param code 三段式功能权限编码
 * @param name 中文显示名称
 * @param module 业务模块标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "声明模块拥有的稳定功能权限元数据，不接受管理页面创建任意权限。")
public record PermissionDefinition(
		@Schema(description = "三段式功能权限编码", requiredMode = Schema.RequiredMode.REQUIRED) String code,
		@Schema(description = "中文显示名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "业务模块标识", requiredMode = Schema.RequiredMode.REQUIRED) String module) {

	private static final Pattern CODE_PATTERN = Pattern.compile("[a-z][a-z0-9-]*:[a-z][a-z0-9-]*:[a-z][a-z0-9-]*");

	/**
	 * 目录注册、授权和资源提供者匹配使用相同的三段式编码。
	 * @param code 待检查的权限编码
	 * @return 编码格式及长度是否有效
	 */
	public static boolean isValidCode(String code) {
		return code != null && code.length() <= 128 && CODE_PATTERN.matcher(code).matches();
	}

	/**
	 * 校验可信模块声明，防止空定义进入权限目录。
	 */
	public PermissionDefinition {
		if (!isValidCode(code) || name == null || name.isBlank() || name.length() > 128 || module == null
				|| !module.matches("[a-z][a-z0-9-]{0,63}")) {
			throw new IllegalArgumentException("无效的模块权限声明");
		}
	}
}
