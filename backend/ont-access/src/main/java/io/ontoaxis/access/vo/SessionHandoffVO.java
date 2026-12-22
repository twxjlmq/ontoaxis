package io.ontoaxis.access.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 新标签页一次性会话交接令牌。
 *
 * @param token 一次性交接令牌，地址中使用后可立即移除
 * @param expiresInSeconds 有效期秒数
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "新标签页一次性会话交接令牌，短时有效且只能使用一次")
public record SessionHandoffVO(
		@Schema(description = "一次性交接令牌，新标签页核验后立即从地址移除", requiredMode = Schema.RequiredMode.REQUIRED) String token,
		@Schema(description = "令牌有效期秒数", requiredMode = Schema.RequiredMode.REQUIRED) long expiresInSeconds) {

	@Override
	public String toString() {
		return "SessionHandoffVO[已隐藏]";
	}

}
