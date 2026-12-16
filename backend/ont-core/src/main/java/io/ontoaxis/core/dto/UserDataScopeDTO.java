package io.ontoaxis.core.dto;

import java.util.Set;

/**
 * 当前操作在一个可信身份域内允许访问的创建人集合，部门已按实时直属成员展开。
 *
 * @param issuer 可信身份源
 * @param all 是否允许该身份域内全部有效归属
 * @param userIds 允许的创建人或业务负责人 ID，非全量时空集合拒绝全部数据
 * @author 乌草坡
 * @since 0.1.0
 */
public record UserDataScopeDTO(String issuer, boolean all, Set<String> userIds) {

	/**
	 * 拒绝无来源或无效的身份标识，防止查询条件与单条判定不一致。
	 */
	public UserDataScopeDTO {
		userIds = Set.copyOf(userIds);
		if (issuer == null || issuer.isBlank() || userIds.stream().anyMatch(String::isBlank)) {
			throw new IllegalArgumentException("数据范围的身份源和用户标识不能为空");
		}
	}

	/**
	 * 按可信归属判定，不使用修改人、显示名或请求中的主体。
	 * @param ownerIssuer 数据所属身份域
	 * @param ownerSubject 数据库记录的创建人或业务负责人 ID
	 * @return 身份域一致且真实归属在当前操作的范围内
	 */
	public boolean hasDataPermission(String ownerIssuer, String ownerSubject) {
		return this.issuer.equals(ownerIssuer) && ownerSubject != null && !ownerSubject.isBlank()
				&& (this.all || this.userIds.contains(ownerSubject));
	}

}
