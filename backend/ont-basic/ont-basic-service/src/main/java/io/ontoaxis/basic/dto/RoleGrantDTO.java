package io.ontoaxis.basic.dto;

/**
 * 有效角色及授予来源，直接分配与多个群组可以同时生效。
 *
 * @param roleId 角色标识
 * @param code 角色编码
 * @param name 角色名称
 * @param direct 是否直接分配
 * @param groupId 直属群组标识，无群组授权时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record RoleGrantDTO(String roleId, String code, String name, boolean direct, String groupId) {
}
