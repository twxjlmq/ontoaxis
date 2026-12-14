package io.ontoaxis.basic.service.impl;

import java.util.Locale;
import java.util.Optional;

import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.repository.IdentityMappingRepository;
import io.ontoaxis.basic.service.IdentityDirectoryService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityMappingService;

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

	/**
	 * @param identityMappingRepository 未配置业务数据库时不装配身份仓储
	 */
	public DefaultIdentityDirectoryService(Optional<IdentityMappingRepository> identityMappingRepository) {
		this.identityMappingRepository = identityMappingRepository;
	}

	@Override
	public AccessPage<IdentityDTO> findIdentities(String q, int page, int size) {
		PageRequest.validateSearch(q, page, size);
		var repository = this.identityMappingRepository
			.orElseThrow(() -> new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库"));
		var result = repository.findIdentities(q.toLowerCase(Locale.ROOT),
				org.springframework.data.domain.PageRequest.of(page - 1, size));
		return new AccessPage<>(result.getContent(), result.getTotalElements());
	}

	@Override
	@Transactional
	public void syncVerifiedIdentity(AuthenticatedIdentity identity) {
		var repository = this.identityMappingRepository.orElse(null);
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
				identity.displayName() == null ? "" : identity.displayName().strip());
	}

}
