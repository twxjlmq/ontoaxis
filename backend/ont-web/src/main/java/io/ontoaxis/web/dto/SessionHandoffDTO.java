package io.ontoaxis.web.dto;

/**
 * 新标签页会话交接令牌及有效期。
 *
 * @param token 一次性交接令牌原文
 * @param expiresInSeconds 有效期秒数
 * @author 乌草坡
 * @since 0.1.0
 */
public record SessionHandoffDTO(String token, long expiresInSeconds) {

	@Override
	public String toString() {
		return "SessionHandoffDTO[已隐藏]";
	}

}
