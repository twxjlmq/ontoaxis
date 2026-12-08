package io.ontoaxis.platform.dto;

import java.util.Set;

/**
 * 服务端按操作权限合并的有限数据范围；必须同时满足资源的签发者隔离。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ResolvedDataScopeDTO(String issuer, boolean all, Set<String> userIds, Set<String> departmentIds) {
	public ResolvedDataScopeDTO {
		userIds = Set.copyOf(userIds);
		departmentIds = Set.copyOf(departmentIds);
	}

	/**
	 * 判定可信资源归属，归属缺失或来源不一致一律不允许。
	 * @param ownerIssuer 资源归属的身份签发者
	 * @param ownerSubject 数据所有者稳定主体，可缺省
	 * @param departmentId 数据归属部门，可缺省
	 * @return 是否属于已解析范围，不替代业务状态和功能权限校验
	 */
	public boolean allows(String ownerIssuer, String ownerSubject, String departmentId) {
		if (this.issuer == null || this.issuer.isBlank() || !this.issuer.equals(ownerIssuer))
			return false;
		boolean hasOwner = ownerSubject != null && !ownerSubject.isBlank();
		boolean hasDepartment = departmentId != null && !departmentId.isBlank();
		return (hasOwner || hasDepartment) && (this.all || (hasOwner && this.userIds.contains(ownerSubject))
				|| (hasDepartment && this.departmentIds.contains(departmentId)));
	}
}
