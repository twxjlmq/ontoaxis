package io.ontoaxis.llm.integration;

import java.net.URI;

/**
 * 仅供请求模型接口时使用，不在日志中暴露凭据。
 *
 * @param endpoint 已校验的完整请求地址
 * @param apiKey 当前调用的 Bearer 密钥，无需认证时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record ModelConnection(URI endpoint, String apiKey) {
	@Override
	public String toString() {
		return "ModelConnection[redacted]";
	}
}
