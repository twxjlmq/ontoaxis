package io.ontoaxis.system.service.impl;

import java.util.Map;
import java.util.Optional;

import io.ontoaxis.platform.audit.OperationAuditEvent;
import io.ontoaxis.platform.audit.OperationAuditService;
import io.ontoaxis.platform.dto.RoleDataScopeDTO;
import io.ontoaxis.platform.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.platform.security.identity.DirectoryDepartment;
import io.ontoaxis.platform.security.identity.DirectoryUser;
import io.ontoaxis.platform.security.policy.DataScopeMode;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.repository.RoleDataScopeRepository;
import io.ontoaxis.system.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.system.repository.RoleRepository;
import io.ontoaxis.system.service.RoleDataScopeWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 复验管理员和预期版本，原子保存范围及目标并写审计；提交后记录有限日志。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultRoleDataScopeWriter implements RoleDataScopeWriter {

	private static final Logger logger = LoggerFactory.getLogger(DefaultRoleDataScopeWriter.class);

	private final RoleRepository roleRepository;

	private final RoleDataScopeRepository roleDataScopeRepository;

	private final RoleDataScopeTargetRepository roleDataScopeTargetRepository;

	private final Optional<OperationAuditService> operationAuditService;

	/**
	 * 创建事务写入器。
	 * @param roleRepository 角色
	 * @param roleDataScopeRepository 范围
	 * @param roleDataScopeTargetRepository 目标
	 * @param subjectRoleRepository 管理员身份
	 * @param operationAuditService 同事务审计
	 */
	public DefaultRoleDataScopeWriter(RoleRepository roleRepository, RoleDataScopeRepository roleDataScopeRepository,
			RoleDataScopeTargetRepository roleDataScopeTargetRepository,
			Optional<OperationAuditService> operationAuditService) {
		this.roleRepository = roleRepository;
		this.roleDataScopeRepository = roleDataScopeRepository;
		this.roleDataScopeTargetRepository = roleDataScopeTargetRepository;
		this.operationAuditService = operationAuditService;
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
		this.roleDataScopeRepository.saveRoleDataScope(next, version);
		this.roleDataScopeTargetRepository.replaceTargets(roleId, targets);
		this.operationAuditService.orElseThrow(() -> new BusinessException(503, "AUDIT_UNAVAILABLE", "操作审计服务不可用"))
			.recordOperation(new OperationAuditEvent("ROLE_DATA_SCOPE", roleId, "ROLE_DATA_SCOPE_UPDATED",
					metadata.actor(), "配置角色数据范围 " + role.code(), snapshot(previous, previousTargets),
					snapshot(next, targets), null, next.version()));
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				logger.info("角色数据权限已提交 roleId={} mode={} version={} userCount={} departmentCount={}", roleId, mode,
						next.version(), targets.users().size(), targets.departments().size());
			}
		});
		return next;
	}

	/**
	 * 只采集授权必要目标，避免记录上游身份原始资料。
	 * @param scope 范围
	 * @param targets 目标
	 * @return 审计白名单
	 */
	private Map<String, Object> snapshot(RoleDataScopeDTO scope, RoleDataScopeTargetsDTO targets) {
		return Map.of("issuer", scope.issuer(), "mode", scope.mode().name(), "version", scope.version(), "userIds",
				targets.users().stream().map(DirectoryUser::id).toList(), "departmentIds",
				targets.departments().stream().map(DirectoryDepartment::id).toList());
	}

}
