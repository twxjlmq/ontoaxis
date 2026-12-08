package io.ontoaxis.system.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 成员角色修改请求。
 *
 * @param issuer 已登记身份的可信签发者
 * @param subject 所选身份的稳定主体标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "成员角色修改请求。")
public record RoleMemberVO(
		@Schema(description = "已登记身份的可信签发者", requiredMode = Schema.RequiredMode.REQUIRED) String issuer,
		@Schema(description = "所选身份的稳定主体标识", requiredMode = Schema.RequiredMode.REQUIRED) String subject) {
}
