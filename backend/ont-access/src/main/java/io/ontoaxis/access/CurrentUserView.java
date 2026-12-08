package io.ontoaxis.access;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 提供给浏览器的最小当前用户信息，不包含认证令牌。
 *
 * @param subject 身份源内稳定主体标识
 * @param username 展示用户名，不作为身份主键
 * @param displayName 展示名称
 * @param administrator 当前稳定身份是否具有本枢管理员授权
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "提供给浏览器的最小当前用户信息，不包含认证令牌。")
public record CurrentUserView(
		@Schema(description = "身份源内稳定主体标识", requiredMode = Schema.RequiredMode.REQUIRED) String subject,
		@Schema(description = "展示用户名，不作为身份主键", requiredMode = Schema.RequiredMode.REQUIRED) String username,
		@Schema(description = "展示名称", requiredMode = Schema.RequiredMode.REQUIRED) String displayName,
		@Schema(description = "当前稳定身份是否具有本枢管理员授权", requiredMode = Schema.RequiredMode.REQUIRED) boolean administrator) {
}
