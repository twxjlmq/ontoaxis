package io.ontoaxis.system.model;

import io.ontoaxis.core.Auditable;

/**
 * 映射 ont_role 的角色定义及并发版本，不作为 HTTP 响应契约。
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
public record RoleModel(String id, String code, String name, boolean enabled, boolean builtin,
		long version) implements Auditable {
}
