package io.ontoaxis.basic.service.impl;

import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.basic.dto.DirectoryDetailDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysIdentity;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.basic.repository.impl.IdentityAccessStore;
import io.ontoaxis.basic.service.IdentityAccessService;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 本地身份访问和个人时区管理的业务实现。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultIdentityAccessService implements IdentityAccessService {

	private final IdentityAccessStore identityAccessStore;

	private final SubjectRoleRepository subjectRoleRepository;

	private final RoleRepositoryOperations roleRepositoryOperations;

	private final IdentityDirectoryService identityDirectoryService;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	/**
	 * 注入本地身份访问和个人时区管理的依赖。
	 * @param identityAccessStore 本地访问状态
	 * @param subjectRoleRepository 角色来源
	 * @param roleRepositoryOperations 角色定义
	 * @param identityDirectoryService 已验证身份存储
	 * @param identityPlatformDirectory 身份目录
	 */
	public DefaultIdentityAccessService(IdentityAccessStore identityAccessStore,
			SubjectRoleRepository subjectRoleRepository, RoleRepositoryOperations roleRepositoryOperations,
			IdentityDirectoryService identityDirectoryService, IdentityPlatformDirectory identityPlatformDirectory) {
		this.identityAccessStore = identityAccessStore;
		this.subjectRoleRepository = subjectRoleRepository;
		this.roleRepositoryOperations = roleRepositoryOperations;
		this.identityDirectoryService = identityDirectoryService;
		this.identityPlatformDirectory = identityPlatformDirectory;
	}

	@Override
	public DirectoryDetailDTO detail(String subject) {
		String issuer = this.identityPlatformDirectory.issuer();
		DirectoryUser user = this.identityPlatformDirectory.getUser(subject);
		List<DirectoryDepartment> groups = this.identityPlatformDirectory.findUserDepartments(subject);
		Set<String> groupIds = groups.stream().map(DirectoryDepartment::id).collect(Collectors.toSet());
		SysIdentity local = this.identityAccessStore.findIdentity(issuer, subject).orElse(null);
		DirectoryUser detail = local == null ? user : new DirectoryUser(user.id(), user.username(), user.displayName(),
				user.enabled(), RecordAuditDTO.from(local));
		return new DirectoryDetailDTO(issuer, detail, groups,
				user.enabled() ? this.subjectRoleRepository.findGrants(issuer, subject, groupIds) : List.of(),
				local != null && local.isSuspended(), local == null ? 0 : local.getAccessVersion());
	}

	@Override
	@Transactional
	public void changeAccess(AuthenticatedIdentity target, boolean suspended, long version, WriteMetadataDTO metadata) {
		if (target.issuer().equals(metadata.actor().issuer()) && target.subject().equals(metadata.actor().subject()))
			throw new BusinessException(409, "SELF_ACCESS", "不能变更自己的访问状态");
		RoleDTO admin = this.roleRepositoryOperations.findRoleByCode("system_admin").orElseThrow();
		this.roleRepositoryOperations.getRoleByIdForUpdate(admin.id());
		if (suspended && this.subjectRoleRepository.isAdministrator(target))
			throw new BusinessException(409, "ADMIN_ACCESS", "请先撤销该用户的管理员角色");
		this.identityDirectoryService.syncVerifiedIdentity(target, metadata.actor());
		this.identityAccessStore.changeAccess(target, suspended, version, metadata);
	}

	@Override
	@Transactional(readOnly = true)
	public String timeZone(AuthenticatedIdentity identity) {
		return this.identityAccessStore.findIdentity(identity.issuer(), identity.subject())
			.map(SysIdentity::getTimeZone)
			.orElse("");
	}

	@Override
	@Transactional
	public void saveTimeZone(AuthenticatedIdentity identity, String timeZone) {
		if (!timeZone.isEmpty() && !ZoneId.getAvailableZoneIds().contains(timeZone))
			throw new BusinessException(400, "INVALID_TIME_ZONE", "请选择有效时区");
		this.identityDirectoryService.syncVerifiedIdentity(identity);
		this.identityAccessStore.saveTimeZone(identity, timeZone.isEmpty() ? null : timeZone);
	}

}
