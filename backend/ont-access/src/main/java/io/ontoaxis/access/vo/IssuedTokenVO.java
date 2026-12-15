package io.ontoaxis.access.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 仅创建或轮换时返回一次的令牌。
 *
 * @param token 令牌原文，请立即保管
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "仅创建或轮换时返回一次的令牌")
public record IssuedTokenVO(
		@Schema(description = "令牌原文，请立即保管", requiredMode = Schema.RequiredMode.REQUIRED) String token) {
	@Override
	public String toString() {
		return "IssuedTokenVO[已隐藏]";
	}
}
