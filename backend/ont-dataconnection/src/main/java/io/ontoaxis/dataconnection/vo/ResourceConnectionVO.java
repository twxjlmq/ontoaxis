package io.ontoaxis.dataconnection.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 非数据库来源的接入参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "文档或接口连接")
public record ResourceConnectionVO(
		@NotBlank @Pattern(regexp = "document|rest-api|online-document") @Schema(description = "来源类型",
				requiredMode = Schema.RequiredMode.REQUIRED) String connector,
		@NotBlank @Size(max = 1024) @Schema(description = "原件标识或受信任的 HTTPS 直链",
				requiredMode = Schema.RequiredMode.REQUIRED) String target,
		@jakarta.validation.Valid @Schema(description = "授权信息，省略时仅允许原地址沿用已有授权",
				accessMode = Schema.AccessMode.WRITE_ONLY) RemoteAuthVO auth,
		@Schema(description = "仅保存接口基础地址，不对基础地址执行 GET 试连") Boolean baseOnly) {
	/** 仅向业务层提交本次填写的凭据。 */
	public io.ontoaxis.dataconnection.dto.RemoteAuthDTO credentials() {
		return auth == null ? null : auth.toDTO();
	}

	@Override
	public String toString() {
		return "ResourceConnectionVO[redacted]";
	}
}
