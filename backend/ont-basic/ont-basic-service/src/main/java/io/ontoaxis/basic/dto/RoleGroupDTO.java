package io.ontoaxis.basic.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 角色与直属群组的绑定。
 *
 * @param id 绑定标识
 * @param roleId 角色标识
 * @param issuer 可信签发者
 * @param groupId 群组标识
 * @param path 群组路径
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record RoleGroupDTO(String id, String roleId, String issuer, String groupId, String path, RecordAuditDTO audit) {

}
