package io.ontoaxis.access.vo;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 应用接入配置。
 *
 * @param name 应用名称
 * @param clientId 独立的 Keycloak client ID
 * @param ownerSubject 负责人主体标识
 * @param purpose 应用用途
 * @param roleId 普通业务角色
 * @param scopes 允许访问的功能编码
 * @param version 编辑时必须提交原版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "应用接入配置")
public record MachineApplicationVO(
		@Schema(description = "应用名称",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 80) String name,
		@Schema(description = "独立的 Keycloak client ID",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 255) String clientId,
		@Schema(description = "负责人主体标识",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 255) String ownerSubject,
		@Schema(description = "应用用途",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 300) String purpose,
		@Schema(description = "普通业务角色",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 50) String roleId,
		@Schema(description = "允许访问的功能编码",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotEmpty @Size(max = 32) Set<@NotBlank String> scopes,
		@Schema(description = "编辑时必须提交原版本", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) @PositiveOrZero Long version) {

}
