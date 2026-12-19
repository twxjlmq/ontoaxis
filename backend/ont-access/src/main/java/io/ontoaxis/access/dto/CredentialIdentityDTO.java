package io.ontoaxis.access.dto;

import java.time.OffsetDateTime;
import java.util.Set;

/**
 * 用于在线核验的最小凭据事实，不包含摘要或令牌。
 *
 * @param id 凭据标识
 * @param issuer 签发者
 * @param subject 主体标识
 * @param roleId 机器角色，个人为空
 * @param clientId 机器客户端，个人为空
 * @param scopes 限定范围
 * @param validAfter 生效时刻
 * @param expiresAt 个人到期时间，机器为空
 * @param tools 机器可见工具
 * @param resources 机器资源范围
 * @param version 管理版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record CredentialIdentityDTO(String id, String issuer, String subject, String roleId, String clientId,
		Set<String> scopes, OffsetDateTime validAfter, OffsetDateTime expiresAt, long version, Set<String> tools,
		Set<String> resources) {

}
