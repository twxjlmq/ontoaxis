package io.ontoaxis.system.service.impl;

import java.util.Map;

import io.ontoaxis.platform.dto.DataChangeMetadataDTO;
import io.ontoaxis.platform.dto.RoleDataScopeDTO;
import io.ontoaxis.platform.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.platform.event.DataChangePublisher;
import io.ontoaxis.platform.security.policy.DataScopeMode;
import io.ontoaxis.platform.service.impl.AbstractCrudService;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.model.RoleDataScopeModel;
import io.ontoaxis.system.repository.RoleDataScopeRepository;
import io.ontoaxis.system.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.system.repository.RoleRepository;
import io.ontoaxis.system.service.RoleDataScopeWriter;

import org.springframework.transaction.annotation.Transactional;

/**
 * 复验管理员和预期版本，原子保存范围及目标，提交后由通用模板通知消费者。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultRoleDataScopeWriter extends AbstractCrudService<RoleDataScopeModel> implements RoleDataScopeWriter {

	private final RoleRepository roleRepository;

	private final RoleDataScopeRepository roleDataScopeRepository;

	private final RoleDataScopeTargetRepository roleDataScopeTargetRepository;

	/**
	 * 创建事务写入器。
	 * @param roleRepository 角色
	 * @param roleDataScopeRepository 范围
	 * @param roleDataScopeTargetRepository 目标
	 * @param dataChangePublisher 通用变更通知
	 */
	public DefaultRoleDataScopeWriter(RoleRepository roleRepository, RoleDataScopeRepository roleDataScopeRepository,
			RoleDataScopeTargetRepository roleDataScopeTargetRepository, DataChangePublisher dataChangePublisher) {
		super(dataChangePublisher);
		this.roleRepository = roleRepository;
		this.roleDataScopeRepository = roleDataScopeRepository;
		this.roleDataScopeTargetRepository = roleDataScopeTargetRepository;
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
		var previousTargets = this.roleDataScopeTargetRepository.findTargets(roleId);
		var next = new RoleDataScopeDTO(roleId, issuer, mode, version + 1);
		update(new RoleDataScopeModel(previous, previousTargets), () -> {
			this.roleDataScopeRepository.saveRoleDataScope(next, version);
			this.roleDataScopeTargetRepository.replaceTargets(roleId, targets);
			return new RoleDataScopeModel(next, targets);
		}, after -> new DataChangeMetadataDTO("ROLE_DATA_SCOPE", roleId, "ROLE_DATA_SCOPE_UPDATED", metadata.actor(),
				null, next.version(), Map.of()));
		return next;
	}

}
