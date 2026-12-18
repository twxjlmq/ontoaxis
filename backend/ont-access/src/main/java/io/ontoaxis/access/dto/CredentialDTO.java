package io.ontoaxis.access.dto;

import java.time.OffsetDateTime;
import java.util.Set;

import io.ontoaxis.core.dto.RecordAuditDTO;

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
public record CredentialDTO(String id, String ownerSubject, String ownerName, String name, Set<String> scopes,
		String clientId, String roleId, String purpose, OffsetDateTime validAfter, OffsetDateTime expiresAt,
		OffsetDateTime revokedAt, OffsetDateTime lastUsedAt, long version, RecordAuditDTO audit) {

}
