package io.ontoaxis.basic.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;

/**
 * 映射 sys_role 的角色定义及并发版本，不作为 HTTP 响应契约。
 *
 * @param id UUID格式的角色独立字符串标识
 * @param code 创建后保持稳定的角色编码
 * @param name 角色显示名称
 * @param enabled 角色是否启用
 * @param builtin 是否为受保护的内置角色
 * @param version 角色及其授权聚合的并发版本
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record RoleDTO(String id, String code, String name, boolean enabled, boolean builtin, long version,
		RecordAuditDTO audit) {

	/**
	 * 在加锁后的角色快照上校验显式修改或完整权限替换的前置条件。
	 * @param expectedVersion 客户端提交的角色版本
	 */
	public void verifyEditable(long expectedVersion) {
		if (version != expectedVersion) {
			throw new BusinessException(409, "VERSION_CONFLICT", "角色已被修改，请刷新");
		}
		if (builtin) {
			throw new BusinessException(403, "BUILTIN_ROLE", "内置角色不能修改");
		}
	}

}
