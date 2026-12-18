package io.ontoaxis.dataconnection.dto;

/**
 * 仅在受控客户端与加密存储之间传递的飞书用户授权。
 *
 * @param accessToken 短期访问令牌
 * @param refreshToken 单次使用的刷新令牌
 * @param expiresAt 访问令牌到期的 Unix 秒数
 * @author 乌草坡
 * @since 0.1.0
 */
public record FeishuTokenDTO(String accessToken, String refreshToken, long expiresAt) {
	@Override
	public String toString() {
		return "FeishuTokenDTO[redacted]";
	}
}
