package io.ontoaxis.platform.dto;

import io.ontoaxis.platform.security.policy.DataScopeMode;

/**
 * 角色数据范围持久化快照；版本零表示尚未配置，签发者限定目录来源。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record RoleDataScopeDTO(String roleId, String issuer, DataScopeMode mode, long version) {
}
