package io.ontoaxis.dataconnection.dto;

import java.util.Map;
import io.ontoaxis.dataconnection.entity.RemoteAuthType;

/**
 * 仅用于受控出站请求的授权资料，禁止记录或作为响应返回。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record RemoteAuthDTO(RemoteAuthType type, String principal, String secret, String tokenUrl, String scope,
		Map<String, String> headers) {
	@Override
	public String toString() {
		return "RemoteAuthDTO[redacted]";
	}
}
