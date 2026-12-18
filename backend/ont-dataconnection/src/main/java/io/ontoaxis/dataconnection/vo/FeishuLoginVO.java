package io.ontoaxis.dataconnection.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 飞书登录入口，不包含令牌、密钥或校验串。
 *
 * @param loginId 当前会话内草稿授权引用
 * @param authorizationUrl 飞书授权页面
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "飞书登录入口")
public record FeishuLoginVO(@Schema(description = "当前登录标识", requiredMode = Schema.RequiredMode.REQUIRED) String loginId,
		@Schema(description = "飞书授权页地址", requiredMode = Schema.RequiredMode.REQUIRED) String authorizationUrl) {
	@Override
	public String toString() {
		return "FeishuLoginVO[redacted]";
	}
}
