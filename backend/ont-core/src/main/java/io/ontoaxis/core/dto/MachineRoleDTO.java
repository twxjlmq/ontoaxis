package io.ontoaxis.core.dto;

import java.util.Set;

/**
 * 允许用于机器应用的普通角色及权限。
 *
 * @param id 普通角色标识
 * @param name 名称
 * @param permissions 有效权限集合
 * @author 乌草坡
 * @since 0.1.0
 */
public record MachineRoleDTO(String id, String name, Set<String> permissions) {

}
