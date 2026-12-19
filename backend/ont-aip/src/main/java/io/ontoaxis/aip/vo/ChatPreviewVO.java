package io.ontoaxis.aip.vo;

import java.time.Instant;

import io.ontoaxis.aip.dto.ChatPreviewDTO;
import io.ontoaxis.object.vo.ActionResultVO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 会话中待确认的动作变更。
 *
 * @param token 本次预检凭证
 * @param expiresAt 凭证失效时间
 * @param result 动作影响
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "会话中待确认的动作变更")
public record ChatPreviewVO(@Schema(description = "本次预检凭证", requiredMode = Schema.RequiredMode.REQUIRED) String token,
		@Schema(description = "凭证失效时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant expiresAt,
		@Schema(description = "动作影响", requiredMode = Schema.RequiredMode.REQUIRED) ActionResultVO result) {

	/**
	 * @param preview 预检结果
	 * @return 仅向本次请求返回的凭证和动作影响
	 */
	public static ChatPreviewVO from(ChatPreviewDTO preview) {
		return new ChatPreviewVO(preview.token(), preview.expiresAt(), ActionResultVO.from(preview.result()));
	}

	@Override
	public String toString() {
		return "ChatPreviewVO[redacted]";
	}
}
