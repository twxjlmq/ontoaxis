package io.ontoaxis.basic.service.impl;

import io.ontoaxis.core.dto.RoleDataScopeDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.security.policy.DataScopeMode;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.repository.RoleDataScopeRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.service.RoleDataScopeWriter;

import org.springframework.transaction.annotation.Transactional;

/**
 * 复验管理员和预期版本，原子保存范围及目标，提交后由通用模板通知消费者。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@org.springframework.stereotype.Service
public class DefaultRoleDataScopeWriter implements RoleDataScopeWriter {

	private final RoleRepositoryOperations roleRepository;

	private final RoleDataScopeRepository roleDataScopeRepository;

	/**
	 * 创建事务写入器。
	 * @param roleRepository 角色
	 * @param roleDataScopeRepository 范围
	 */
	public DefaultRoleDataScopeWriter(RoleRepositoryOperations roleRepository,
			RoleDataScopeRepository roleDataScopeRepository) {
		this.roleRepository = roleRepository;
		this.roleDataScopeRepository = roleDataScopeRepository;
	}

	@Override
	@Transactional
	public RoleDataScopeDTO save(String roleId, String issuer, DataScopeMode mode, RoleDataScopeTargetsDTO targets,
			long version, WriteMetadataDTO metadata) {
		metadata.verifyVersion(this.roleRepository.getRoleByIdForUpdate(roleId).version());
		if (issuer == null || issuer.isBlank() || mode == null || version < 0 || version == Long.MAX_VALUE
				|| targets == null || targets.users().size() > 100 || targets.departments().size() > 100)
			throw new BusinessException(400, "INVALID_DATA_SCOPE", "数据权限配置不合法");
		var role = this.roleRepository.getRoleById(roleId);
		if (role.builtin())
			throw new BusinessException(403, "BUILTIN_ROLE", "内置角色的数据权限由系统维护");
		var previous = this.roleDataScopeRepository.findByRoleId(roleId)
			.orElse(new RoleDataScopeDTO(roleId, issuer, DataScopeMode.SELF, 0));
		if (previous.version() != version)
			throw new BusinessException(409, "VERSION_CONFLICT", "数据权限已被修改，请刷新后重试");
		var next = new RoleDataScopeDTO(roleId, issuer, mode, version + 1);
		this.roleDataScopeRepository.saveConfiguration(next, targets, version, metadata);
		return next;
	}

}
