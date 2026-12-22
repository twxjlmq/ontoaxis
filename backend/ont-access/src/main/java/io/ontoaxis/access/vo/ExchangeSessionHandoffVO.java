package io.ontoaxis.access.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 核验新标签页会话交接令牌的请求。
 *
 * @param token 新标签页地址中携带的一次性令牌
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "核验新标签页会话交接令牌")
public record ExchangeSessionHandoffVO(@Schema(description = "新标签页地址中携带的一次性交接令牌",
		requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 256) String token) {

}
