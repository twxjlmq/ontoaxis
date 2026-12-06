package io.ontoaxis.access.service.support;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ontoaxis.access.repository.PermissionRepository;
import io.ontoaxis.access.service.AuthorizationService;
import io.ontoaxis.access.service.RoleManagementService;
import io.ontoaxis.access.service.RoleMemberService;
import io.ontoaxis.access.service.RolePermissionService;
import io.ontoaxis.platform.capability.PermissionDefinition;
import io.ontoaxis.platform.web.BusinessException;

/**
 * 统一校验权限列表形状、操作者委派范围及仍有效的原有授权。
 * <p>
 * 由{@link RoleManagementService}、{@link RolePermissionService}和{@link RoleMemberService}共享同一委派规则。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class RoleDelegationPolicy {

	private final AuthorizationService authorizationService;

	private final PermissionCatalogService permissionCatalogService;

	private final PermissionRepository permissionRepository;

	/**
	 * 装配此服务的明确协作者。
	 * @param authorizationService 实时权限门禁及授权写锁
	 * @param permissionCatalogService 代码声明权限目录
	 * @param permissionRepository 权限启用状态查询
	 */
	public RoleDelegationPolicy(AuthorizationService authorizationService,
			PermissionCatalogService permissionCatalogService, PermissionRepository permissionRepository) {
		this.authorizationService = authorizationService;
		this.permissionCatalogService = permissionCatalogService;
		this.permissionRepository = permissionRepository;
	}

	/**
	 * 禁止委派或移除超出操作者持有范围的权限。
	 * @param permissions 需要委派的权限编码集合
	 */
	public void checkDelegation(List<String> permissions) {
		if (!this.authorizationService.currentPermissions().containsAll(permissions)) {
			throw new BusinessException(403, "DELEGATION_DENIED", "不能委派自身未持有的权限");
		}
	}

	/**
	 * 旧权限中只有仍启用且由模块声明的权限需要委派范围校验。
	 * @param permissions 角色当前关联的权限
	 */
	public void checkExistingDelegation(List<String> permissions) {
		Set<String> declared = new HashSet<>(
				this.permissionCatalogService.findDefinitions().stream().map(PermissionDefinition::code).toList());
		checkDelegation(this.permissionRepository.findEnabledPermissionCodes(permissions)
			.stream()
			.filter(declared::contains)
			.toList());
	}

	/**
	 * 限制权限增量集合形状和容量。
	 * @param codes 待变更权限编码集合
	 */
	public void validatePermissionCodes(List<String> codes) {
		if (codes == null || codes.size() > 500
				|| codes.stream().anyMatch(code -> code == null || code.isBlank() || code.length() > 128)) {
			invalidInput("权限列表不合法");
		}
	}

	/**
	 * 以统一输入错误拒绝非法命令。
	 * @param message 面向用户的输入错误说明
	 */
	private void invalidInput(String message) {
		throw new BusinessException(400, "INVALID_INPUT", message);
	}

}
