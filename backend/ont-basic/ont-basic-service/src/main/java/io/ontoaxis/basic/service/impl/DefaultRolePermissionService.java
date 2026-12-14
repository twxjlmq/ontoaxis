package io.ontoaxis.basic.service.impl;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.repository.RolePermissionRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.service.PermissionCatalogService;
import io.ontoaxis.basic.service.RolePermissionService;
import io.ontoaxis.core.exception.BusinessException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 执行角色权限查询、增量变更和显式整批替换；真实变化才推进版本并发布变更。
 * <p>
 * 权限差量与显式替换校验数据和版本；实际写入、版本推进及通知由所属仓储完成。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultRolePermissionService implements RolePermissionService {

	private final RoleRepositoryOperations roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final PermissionCatalogService permissionCatalogService;

	/**
	 * 装配此服务的明确协作者。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param permissionCatalogService 代码声明权限目录
	 */
	public DefaultRolePermissionService(RoleRepositoryOperations roleRepository,
			RolePermissionRepository rolePermissionRepository, PermissionCatalogService permissionCatalogService) {
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.permissionCatalogService = permissionCatalogService;
	}

	/**
	 * 查询目标角色已配置的权限。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @return 目标角色配置的权限编码列表
	 */
	@Override
	public List<String> findRolePermissions(String roleId) {
		this.roleRepository.getRoleById(roleId);
		return this.rolePermissionRepository.findRolePermissionCodes(roleId);
	}

	/**
	 * 执行角色权限替换用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param permissionCodes 需要完整替换的权限编码集合
	 * @param version 客户端读取的预期角色版本
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 通过版本及内置保护校验的当前角色
	 */
	@Override
	@Transactional
	public RoleDTO replaceRolePermissions(String roleId, List<String> permissionCodes, long version,
			WriteMetadataDTO metadata) {
		RoleDTO role = this.roleRepository.getRoleByIdForUpdate(roleId);
		metadata.verifyVersion(role.version());
		role.verifyEditable(version);
		if (permissionCodes == null || permissionCodes.size() > 500
				|| permissionCodes.stream().anyMatch(p -> p == null || p.length() > 128)) {
			invalidInput("权限列表不合法");
		}
		validateRegisteredPermissions(permissionCodes);
		return this.rolePermissionRepository.replacePermissionConfiguration(role, new HashSet<>(permissionCodes),
				metadata);
	}

	/**
	 * 增量新增权限，不重复推进版本或发布通知。
	 * @param roleId 角色标识
	 * @param permissionCodes 新增编码
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色
	 */
	@Override
	@Transactional
	public RoleDTO grantRolePermissions(String roleId, List<String> permissionCodes, WriteMetadataDTO metadata) {
		return applyPermissionChanges(roleId, permissionCodes, List.of(), metadata);
	}

	/**
	 * 增量撤销权限，不影响其他权限关联。
	 * @param roleId 角色标识
	 * @param permissionCodes 撤销编码
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 当前角色
	 */
	@Override
	@Transactional
	public RoleDTO revokeRolePermissions(String roleId, List<String> permissionCodes, WriteMetadataDTO metadata) {
		return applyPermissionChanges(roleId, List.of(), permissionCodes, metadata);
	}

	/**
	 * 原子应用授权差量，不需要客户端聚合版本。
	 * @param roleId 角色独立标识
	 * @param grantedPermissionCodes 新增编码
	 * @param revokedPermissionCodes 撤销编码
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 最新角色和版本
	 */
	@Override
	@Transactional
	public RoleDTO changeRolePermissions(String roleId, List<String> grantedPermissionCodes,
			List<String> revokedPermissionCodes, WriteMetadataDTO metadata) {
		return applyPermissionChanges(roleId, grantedPermissionCodes, revokedPermissionCodes, metadata);
	}

	/**
	 * 在调用方角色事务内校验差量，只写入实际增加和撤销的关联。
	 * @param roleId 角色独立标识
	 * @param granted 新增编码
	 * @param revoked 撤销编码
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 最新角色及版本，无变化返回原版本
	 */
	private RoleDTO applyPermissionChanges(String roleId, List<String> granted, List<String> revoked,
			WriteMetadataDTO metadata) {
		RoleDTO role = this.roleRepository.getRoleByIdForUpdate(roleId);
		metadata.verifyVersion(role.version());
		if (role.builtin()) {
			throw new BusinessException(403, "BUILTIN_ROLE", "内置角色不能修改");
		}
		validatePermissionCodes(granted);
		validatePermissionCodes(revoked);
		Set<String> additions = new HashSet<>(granted);
		Set<String> removals = new HashSet<>(revoked);
		if (!Collections.disjoint(additions, removals)) {
			invalidInput("新增和撤销权限不能重叠");
		}
		validateRegisteredPermissions(granted);
		List<String> previousCodes = this.rolePermissionRepository.findRolePermissionCodes(role.id());
		Set<String> current = new HashSet<>(previousCodes);
		additions.removeAll(current);
		removals.retainAll(current);
		if (additions.isEmpty() && removals.isEmpty()) {
			return role;
		}
		return this.rolePermissionRepository.changePermissions(role, previousCodes, additions, removals, metadata);
	}

	/**
	 * 仅新增和替换操作要求权限仍在目录中，允许撤销已下线的编码。
	 * @param codes 要授予的权限编码
	 */
	private void validateRegisteredPermissions(List<String> codes) {
		if (codes.isEmpty()) {
			return;
		}
		if (!this.permissionCatalogService.findDeclaredCodes().containsAll(codes)) {
			invalidInput("包含未注册的权限");
		}
	}

	/**
	 * 以统一输入错误拒绝非法命令。
	 * @param message 面向用户的输入错误说明
	 */
	private void invalidInput(String message) {
		throw new BusinessException(400, "INVALID_INPUT", message);
	}

	/**
	 * @param codes 增量授权或撤销的权限编码
	 */
	private void validatePermissionCodes(List<String> codes) {
		if (codes == null || codes.size() > 500
				|| codes.stream().anyMatch(code -> code == null || code.isBlank() || code.length() > 128)) {
			invalidInput("权限列表不合法");
		}
	}

}
