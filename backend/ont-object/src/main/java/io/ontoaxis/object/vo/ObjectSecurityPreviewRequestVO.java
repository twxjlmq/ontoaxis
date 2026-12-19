package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 仅检查策略的预览请求，不接受模拟的角色或组织信息。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象权限预览请求")
public record ObjectSecurityPreviewRequestVO(
		@NotNull @Valid @Schema(description = "待检查的策略",
				requiredMode = Schema.RequiredMode.REQUIRED) ObjectSecurityWriteVO policy,
		@NotNull @Size(max = 16) @Schema(description = "USER 或 APPLICATION",
				requiredMode = Schema.RequiredMode.REQUIRED) String subjectKind,
		@NotNull @Size(max = 255) @Schema(description = "用户标识或应用客户端编码，用户留空检查本人",
				requiredMode = Schema.RequiredMode.REQUIRED) String subject,
		@NotNull @Size(max = 64) @Schema(description = "样本对象标识，空时仅检查规则范围",
				requiredMode = Schema.RequiredMode.REQUIRED) String objectId) {

	/** 拒绝通过附加参数传递模拟身份。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("预览含有未声明的字段");
	}
}
