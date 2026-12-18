package io.ontoaxis.dataconnection.vo;

import java.util.Map;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.ontoaxis.dataconnection.entity.RemoteAuthType;
import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 远程来源授权输入，编辑替换时整组提交。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "远程授权，仅写入，NONE 表示移除授权")
public record RemoteAuthVO(
		@NotNull @Schema(description = "授权方式", requiredMode = Schema.RequiredMode.REQUIRED) RemoteAuthType type,
		@Size(max = 256) @Schema(description = "用户名或 OAuth 客户端标识") String principal,
		@Size(max = 8192) @Schema(description = "密码、令牌或客户端密钥", format = "password",
				accessMode = Schema.AccessMode.WRITE_ONLY) String secret,
		@Size(max = 1024) @Schema(description = "OAuth 令牌端点") String tokenUrl,
		@Size(max = 512) @Schema(description = "以空格分隔的授权范围") String scope,
		@Size(max = 8) @Schema(description = "API Key 或自定义请求头，所有值均保密",
				accessMode = Schema.AccessMode.WRITE_ONLY) Map<@NotBlank @Size(max = 64) String, @NotBlank @Size(
						max = 8192) String> headers,
		@Size(max = 50) @Schema(description = "当前会话已完成的飞书登录标识",
				accessMode = Schema.AccessMode.WRITE_ONLY) String loginId) {
	/** 保留原始凭据，禁止将授权值回显到日志。 */
	public RemoteAuthDTO toDTO() {
		if (type == RemoteAuthType.FEISHU || loginId != null)
			throw new io.ontoaxis.core.exception.BusinessException(400, "INVALID_LOGIN", "请通过飞书登录授权");
		return new RemoteAuthDTO(type, principal, secret, tokenUrl, scope, headers);
	}

	@Override
	public String toString() {
		return "RemoteAuthVO[redacted]";
	}
}
