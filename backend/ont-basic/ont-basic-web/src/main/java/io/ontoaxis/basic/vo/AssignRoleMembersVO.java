package io.ontoaxis.basic.vo;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 同一身份源内的角色成员分配请求。
 *
 * @param issuer 所选用户的可信签发者
 * @param subjects 所选用户的稳定主体标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "分配同一身份源的角色成员。")
public record AssignRoleMembersVO(
		@Schema(description = "所选用户的可信签发者",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 512) String issuer,
		@Schema(description = "所选用户的稳定主体标识", requiredMode = Schema.RequiredMode.REQUIRED) @NotEmpty @Size(
				max = 100) List<@NotBlank @Size(max = 255) String> subjects) {
}
