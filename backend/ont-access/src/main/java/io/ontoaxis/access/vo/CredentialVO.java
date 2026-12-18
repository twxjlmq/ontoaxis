package io.ontoaxis.access.vo;

import java.time.OffsetDateTime;
import java.util.Set;

import io.ontoaxis.access.dto.CredentialDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 访问凭据的安全元数据。
 *
 * @param id 凭据标识
 * @param ownerSubject 个人所有者或应用负责人主体
 * @param ownerName 登记时的负责人显示名
 * @param name 凭据或应用名称
 * @param scopes 允许访问的功能编码集合
 * @param clientId Keycloak 机密客户端标识，个人令牌为空
 * @param roleId 普通业务角色稳定标识，个人令牌为空
 * @param purpose 应用用途，个人令牌为空
 * @param validAfter 生效时刻，早于此时签发的机器令牌被拒绝
 * @param expiresAt 个人令牌到期时刻，机器 JWT 由签发者限定
 * @param revokedAt 个人令牌撤销或应用停用时间，生效时为空
 * @param lastUsedAt 最后一次通过身份及授权校验的时刻
 * @param version 管理变更版本
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "访问凭据的安全元数据")
public record CredentialVO(@Schema(description = "凭据标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "个人所有者或应用负责人主体", requiredMode = Schema.RequiredMode.REQUIRED) String ownerSubject,
		@Schema(description = "登记时的负责人显示名", requiredMode = Schema.RequiredMode.REQUIRED) String ownerName,
		@Schema(description = "凭据或应用名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "允许访问的功能编码集合", requiredMode = Schema.RequiredMode.REQUIRED) Set<String> scopes,
		@Schema(description = "Keycloak 机密客户端标识，个人令牌为空", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) String clientId,
		@Schema(description = "普通业务角色稳定标识，个人令牌为空", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) String roleId,
		@Schema(description = "应用用途，个人令牌为空", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) String purpose,
		@Schema(description = "生效时刻，早于此时签发的机器令牌被拒绝",
				requiredMode = Schema.RequiredMode.REQUIRED) OffsetDateTime validAfter,
		@Schema(description = "个人令牌到期时刻，机器 JWT 由签发者限定", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) OffsetDateTime expiresAt,
		@Schema(description = "个人令牌撤销或应用停用时间，生效时为空", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) OffsetDateTime revokedAt,
		@Schema(description = "最后一次通过身份及授权校验的时刻", requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				nullable = true) OffsetDateTime lastUsedAt,
		@Schema(description = "管理变更版本", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@Schema(description = "创建和修改记录", nullable = true) RecordAuditDTO audit) {
	/**
	 * 将安全元数据转为接口视图。
	 * @param value 元数据
	 * @return 凭据视图
	 */
	public static CredentialVO fromDTO(CredentialDTO value) {
		return new CredentialVO(value.id(), value.ownerSubject(), value.ownerName(), value.name(), value.scopes(),
				value.clientId(), value.roleId(), value.purpose(), value.validAfter(), value.expiresAt(),
				value.revokedAt(), value.lastUsedAt(), value.version(), value.audit());
	}
}
