package io.ontoaxis.platform.dto;

import java.util.Set;

/**
 * 提供单条受控记录的可信归属、版本及管理权限关联事实。
 *
 * @param id 稳定记录标识
 * @param version 可选业务版本，需要防止检查后陈旧写入的用例须提供并在业务中比较
 * @param ownerIssuer 归属身份源，无归属的系统配置记录为空
 * @param ownerSubject 真实所属人，不能采用请求提交的值
 * @param departmentId 真实归属部门，可为空
 * @param builtin 是否为受保护的内置配置
 * @param dataScoped 是否为需要行范围校验的归属数据；无归属的系统配置显式为false
 * @param permissionCodes 此记录已关联的有效权限，普通业务资源为空集合
 * @author 乌草坡
 * @since 0.1.0
 */
public record PermissionResourceDTO(String id, Long version, String ownerIssuer, String ownerSubject,
		String departmentId, boolean builtin, Set<String> permissionCodes, boolean dataScoped) {
	/**
	 * 普通业务资源默认需要归属范围检查，系统配置资源须显式标记为无行范围。
	 * @param id 目标标识
	 * @param version 可选业务版本
	 * @param ownerIssuer 真实身份源
	 * @param ownerSubject 真实所有者
	 * @param departmentId 真实部门
	 * @param builtin 内置标记
	 * @param permissionCodes 已关联有效权限
	 */
	public PermissionResourceDTO(String id, Long version, String ownerIssuer, String ownerSubject, String departmentId,
			boolean builtin, Set<String> permissionCodes) {
		this(id, version, ownerIssuer, ownerSubject, departmentId, builtin, permissionCodes, true);
	}

	public PermissionResourceDTO {
		if (id == null || id.isBlank()) {
			throw new IllegalArgumentException("资源标识不能为空");
		}
		if (version != null && version < 0) {
			throw new IllegalArgumentException("资源版本不能小于零");
		}
		permissionCodes = Set.copyOf(permissionCodes);
	}
}
