package io.ontoaxis.access.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 生成独立的 256 位随机令牌，数据库只保存不可回显的 SHA-256 校验摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class PersonalToken {

	public static final String PREFIX = "oax_pat_";

	private static final SecureRandom RANDOM = new SecureRandom();

	/** 无实例。 */
	private PersonalToken() {
	}

	/**
	 * 生成不可预测的个人令牌。
	 * @return 仅供一次性交付的原文
	 */
	public static String generate() {
		byte[] value = new byte[32];
		RANDOM.nextBytes(value);
		return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(value);
	}

	/**
	 * 计算高熵随机令牌的查找键。
	 * @param token 原始令牌
	 * @return 校验摘要
	 */
	public static String digest(String token) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("缺少 SHA-256 支持", exception);
		}
	}

}
