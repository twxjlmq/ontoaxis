package io.ontoaxis.system.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.platform.dto.DataChangeMetadataDTO;
import io.ontoaxis.platform.event.DataChangePublisher;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.service.impl.AbstractCrudService;
import io.ontoaxis.system.model.RoleModel;
import io.ontoaxis.system.repository.RolePermissionRepository;
import io.ontoaxis.system.repository.RoleRepository;
import io.ontoaxis.system.service.RoleChangeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 为授权、成员和初始化等特殊用例发布完整角色变更事实，不选择审计消费者。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultRoleChangeService extends AbstractCrudService<RoleModel> implements RoleChangeService {

	private static final Logger logger = LoggerFactory.getLogger(DefaultRoleChangeService.class);

	private final RoleRepository roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	/**
	 * @param roleRepository 返回业务结果所需的角色查询
	 * @param rolePermissionRepository 当前关联事实
	 * @param dataChangePublisher 通用变更通知
	 */
	public DefaultRoleChangeService(RoleRepository roleRepository, RolePermissionRepository rolePermissionRepository,
			DataChangePublisher dataChangePublisher) {
		super(dataChangePublisher);
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
	}

	@Override
	public void publishRoleChange(AuthenticatedIdentity actor, String operation, RoleModel role, String issuer,
			String subject, List<String> permissionCodes) {
		try {
			AuthenticatedIdentity target = issuer == null && subject == null ? null
					: new AuthenticatedIdentity(issuer, subject, null);
			DataChangeMetadataDTO metadata = new DataChangeMetadataDTO("ROLE", role.id(), operation, actor, target,
					role.version(), Map.of("permissionCodes", List.copyOf(permissionCodes)));
			boolean deleted = "ROLE_DELETED".equals(operation);
			notifyChange(deleted ? role : null, deleted ? null : role, metadata);
		}
		catch (RuntimeException exception) {
			logger.warn("角色变更通知生成失败，分类={}", exception.getClass().getSimpleName());
		}
	}

	@Override
	public RoleModel publishCurrentRoleChange(AuthenticatedIdentity actor, String operation, String roleId,
			String issuer, String subject) {
		RoleModel role = this.roleRepository.getRoleById(roleId);
		try {
			publishRoleChange(actor, operation, role, issuer, subject,
					this.rolePermissionRepository.findRolePermissionCodes(roleId));
		}
		catch (RuntimeException exception) {
			logger.warn("角色通知关联事实采集失败，分类={}", exception.getClass().getSimpleName());
		}
		return role;
	}

	@Override
	public void publishInitialRoleAssignment(String issuer, String subject, RoleModel role,
			List<String> permissionCodes) {
		publishRoleChange(new AuthenticatedIdentity(issuer, subject, null), "ROLE_ASSIGNED", role, issuer, subject,
				permissionCodes);
	}

}
