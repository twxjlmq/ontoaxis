package io.ontoaxis.aip.dto;

import java.time.Instant;

import io.ontoaxis.object.dto.ActionResultDTO;

/**
 * 动作预检结果。
 *
 * @param token 本次预检签发的随机凭证
 * @param expiresAt 最迟确认时间
 * @param result 目标对象及变更内容
 * @author 乌草坡
 * @since 0.1.0
 */
public record ChatPreviewDTO(String token, Instant expiresAt, ActionResultDTO result) {

	@Override
	public String toString() {
		return "ChatPreviewDTO[redacted]";
	}
}
