package io.ontoaxis.access.dto;

/**
 * 只在创建或轮换完成时交付的个人令牌。
 *
 * @param token 一次性交付的原文
 * @author 乌草坡
 * @since 0.1.0
 */
public record IssuedTokenDTO(String token) {
	@Override
	public String toString() {
		return "IssuedTokenDTO[已隐藏]";
	}
}
