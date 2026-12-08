package io.ontoaxis.system.service.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.ontoaxis.platform.audit.OperationAuditEvent;
import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.model.RoleModel;
import io.ontoaxis.system.repository.RolePermissionRepository;
import io.ontoaxis.system.repository.RoleRepository;
import io.ontoaxis.system.service.RoleAuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 读取并组装角色审计白名单信息，委托通用设施同事务保存，提交后记录结果日志。 未采集的历史状态保持缺失；缺少审计提供者时写入失败，不能静默跳过。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultRoleAuditService implements RoleAuditService {

	private static final Logger logger = LoggerFactory.getLogger(DefaultRoleAuditService.class);

	private final RoleRepository roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final Optional<OperationAuditService> operationAuditService;

	/**
	 * 创建角色审计适配器。
	 * @param roleRepository 当前角色快照
	 * @param rolePermissionRepository 角色权限快照
	 * @param operationAuditService 独立只读配置可缺省，实际写审计必须提供
	 */
	public DefaultRoleAuditService(RoleRepository roleRepository, RolePermissionRepository rolePermissionRepository,
			Optional<OperationAuditService> operationAuditService) {
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.operationAuditService = operationAuditService;
	}

	@Override
	public void recordRoleChange(AuthenticatedIdentity actor, String operation, RoleModel role, String issuer,
			String subject, List<String> permissionCodes) {
		AuthenticatedIdentity target = issuer == null && subject == null ? null
				: new AuthenticatedIdentity(issuer, subject, null);
		record(actor, operation, role, target, permissionCodes);
	}

	@Override
	public RoleModel recordCurrentRoleChange(AuthenticatedIdentity actor, String operation, String roleId,
			String issuer, String subject) {
		RoleModel role = this.roleRepository.getRoleById(roleId);
		recordRoleChange(actor, operation, role, issuer, subject,
				this.rolePermissionRepository.findRolePermissionCodes(roleId));
		return role;
	}

	@Override
	public void recordInitialRoleAssignment(String issuer, String subject, RoleModel role,
			List<String> permissionCodes) {
		AuthenticatedIdentity identity = new AuthenticatedIdentity(issuer, subject, null);
		record(identity, "ROLE_ASSIGNED", role, identity, permissionCodes);
	}

	/**
	 * 生成有限角色快照并同步记录审计。
	 * @param actor 操作者
	 * @param operation 操作类型
	 * @param role 角色快照
	 * @param target 可缺省成员目标
	 * @param permissions 权限快照
	 */
	private void record(AuthenticatedIdentity actor, String operation, RoleModel role, AuthenticatedIdentity target,
			List<String> permissions) {
		Map<String, Object> snapshot = new LinkedHashMap<>();
		snapshot.put("roleId", role.id());
		snapshot.put("code", role.code());
		snapshot.put("name", role.name());
		snapshot.put("enabled", role.enabled());
		snapshot.put("builtin", role.builtin());
		snapshot.put("version", role.version());
		snapshot.put("permissionCodes", List.copyOf(permissions));
		boolean deleted = "ROLE_DELETED".equals(operation);
		this.operationAuditService.orElseThrow(() -> new BusinessException(503, "AUDIT_UNAVAILABLE", "操作审计服务不可用"))
			.recordOperation(new OperationAuditEvent("ROLE", role.id(), operation, actor, operation + " " + role.code(),
					deleted ? snapshot : null, deleted ? null : snapshot, target, role.version()));
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				logger.info("角色管理已提交 operation={} roleCode={} version={} actorSubject={}", operation, role.code(),
						role.version(), actor.subject());
			}
		});
	}

}
