package io.ontoaxis.access.service;

/**
 * 提供角色管理展示及并发版本。
 *
 * @param id UUID格式的角色独立字符串标识
 * @param code 创建后保持稳定的角色编码
 * @param name 角色显示名称
 * @param enabled 角色是否启用
 * @param builtin 是否为受保护的内置角色
 * @param version 角色及其授权聚合的并发版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record RoleView(String id, String code, String name, boolean enabled, boolean builtin, long version) {
}
