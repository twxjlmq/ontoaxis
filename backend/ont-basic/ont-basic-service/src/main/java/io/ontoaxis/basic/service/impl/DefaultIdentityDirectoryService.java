package io.ontoaxis.basic.service.impl;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.entity.SysIdentity;
import io.ontoaxis.basic.repository.IdentityMappingRepository;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityMappingService;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 登记经过验证的外部身份显示映射并提供受保护分页查询，不复制身份平台账号。
 * <p>
 * 登录回调遵守{@link IdentityMappingService}契约，管理查询的功能权限由HTTP入口负责。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultIdentityDirectoryService implements IdentityDirectoryService {

	private final Optional<IdentityMappingRepository> identityMappingRepository;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	/**
	 * @param identityMappingRepository 未配置业务数据库时不装配身份仓储
	 * @param identityPlatformDirectory 受信任的实时目录
	 */
	public DefaultIdentityDirectoryService(Optional<IdentityMappingRepository> identityMappingRepository,
			IdentityPlatformDirectory identityPlatformDirectory) {
		this.identityMappingRepository = identityMappingRepository;
		this.identityPlatformDirectory = identityPlatformDirectory;
	}

	@Override
	public AccessPage<IdentityDTO> findIdentities(String q, int page, int size) {
		PageRequest.validateSearch(q, page, size);
		if (this.identityMappingRepository.isEmpty()) {
			throw new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库");
		}
		String issuer = this.identityPlatformDirectory.issuer();
		AccessPage<DirectoryUser> result = this.identityPlatformDirectory.findUsers(q, page, size);
		return new AccessPage<>(result.items()
			.stream()
			.map(user -> new IdentityDTO(issuer, user.id(), user.username(), user.displayName(), null))
			.toList(), result.total());
	}

	@Override
	public List<DirectoryUser> withLocalRecordTimes(List<DirectoryUser> users) {
		if (users.isEmpty() || this.identityMappingRepository.isEmpty()) {
			return users;
		}
		var subjects = users.stream().map(DirectoryUser::id).toList();
		var identities = this.identityMappingRepository.get()
			.findByIssuerAndSubjectIn(this.identityPlatformDirectory.issuer(), subjects)
			.stream()
			.collect(Collectors.toMap(SysIdentity::getSubject, row -> row));
		return users.stream().map(user -> {
			var local = identities.get(user.id());
			return local == null ? user : new DirectoryUser(user.id(), user.username(), user.displayName(),
					user.enabled(), RecordAuditDTO.from(local));
		}).toList();
	}

	@Override
	@Transactional
	public void syncVerifiedIdentity(AuthenticatedIdentity identity) {
		storeVerifiedIdentity(identity, identity);
	}

	@Override
	@Transactional
	public void syncVerifiedIdentity(AuthenticatedIdentity identity, AuthenticatedIdentity actor) {
		storeVerifiedIdentity(identity, actor);
	}

	/**
	 * @param identity 目录或登录流程已验证的身份
	 * @param actor 导致本地记录变更的真实操作人
	 */
	private void storeVerifiedIdentity(AuthenticatedIdentity identity, AuthenticatedIdentity actor) {
		IdentityMappingRepository repository = this.identityMappingRepository.orElse(null);
		if (repository == null) {
			return;
		}
		if (identity.subject() == null || identity.subject().isBlank() || identity.subject().length() > 255
				|| identity.issuer().length() > 512 || identity.username() != null && identity.username().length() > 255
				|| identity.displayName() != null && identity.displayName().length() > 255) {
			throw new BusinessException(400, "INVALID_INPUT", "身份信息超出限制");
		}
		repository.upsertIdentity(identity.issuer(), identity.subject(),
				identity.username() == null ? "" : identity.username(),
				identity.displayName() == null ? "" : identity.displayName().strip(), RecordAuditUtils.actorId(actor),
				actor.recordName());
	}

}
