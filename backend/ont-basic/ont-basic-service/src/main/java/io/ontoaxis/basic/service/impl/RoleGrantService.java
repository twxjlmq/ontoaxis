package io.ontoaxis.basic.service.impl;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.basic.dto.RoleGrantDTO;
import io.ontoaxis.basic.repository.RoleGroupRepository;
import io.ontoaxis.basic.repository.SubjectRoleRepository;
import io.ontoaxis.basic.service.AuthorizationQueryService;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;

import org.springframework.stereotype.Service;

/**
 * 在进入授权只读事务前解析实时直属群组，目录失效时只保留直接分配。
 * <p>
 * 由 {@link IdentityPlatformDirectory} 核验直属群组标识，再委托 {@link AuthorizationQueryService}
 * 在同一事务中按有效角色集合查询权限和数据范围。 没有数据库映射时不发起远程请求，任何情况下都不回放旧的群组授权。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
class RoleGrantService implements AuthorizationDataProvider {

	private final Optional<RoleGroupRepository> roleGroupRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final AuthorizationQueryService authorizationQueryService;

	/**
	 * 注入授权快照与目录查询依赖。
	 * @param roleGroupRepository 群组映射
	 * @param subjectRoleRepository 身份角色查询
	 * @param identityPlatformDirectory 身份目录
	 * @param authorizationQueryService 授权快照查询
	 */
	RoleGrantService(Optional<RoleGroupRepository> roleGroupRepository, SubjectRoleRepository subjectRoleRepository,
			IdentityPlatformDirectory identityPlatformDirectory, AuthorizationQueryService authorizationQueryService) {
		this.roleGroupRepository = roleGroupRepository;
		this.subjectRoleRepository = subjectRoleRepository;
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.authorizationQueryService = authorizationQueryService;
	}

	@Override
	public EffectiveAuthorizationDTO loadAuthorization(AuthenticatedIdentity identity) {
		Set<String> groupIds = findGroupIds(identity.issuer(), identity.subject());
		return this.authorizationQueryService.loadAuthorization(identity, groupIds);
	}

	@Override
	public Set<String> effectiveRoleIds(AuthenticatedIdentity identity) {
		return findGrants(identity.issuer(), identity.subject()).stream()
			.map(RoleGrantDTO::roleId)
			.collect(Collectors.toUnmodifiableSet());
	}

	/**
	 * 查询实时生效角色，不将群组成员持久化。
	 * @param issuer 可信签发者
	 * @param subject 已验证主体
	 * @return 有效角色及授予来源
	 */
	List<RoleGrantDTO> findGrants(String issuer, String subject) {
		Set<String> groupIds = findGroupIds(issuer, subject);
		return this.subjectRoleRepository.findGrants(issuer, subject, groupIds);
	}

	/**
	 * 仅匹配当前受信任目录，远程故障不得使用陈旧群组授予权限。
	 * @param issuer 签发者
	 * @param subject 主体标识
	 * @return 已在线核验的直属群组标识
	 */
	private Set<String> findGroupIds(String issuer, String subject) {
		if (this.roleGroupRepository.isEmpty() || !this.roleGroupRepository.get().existsByIssuer(issuer))
			return Set.of();
		try {
			return issuer.equals(this.identityPlatformDirectory.issuer())
					? this.identityPlatformDirectory.findUserDepartmentIds(subject) : Set.of();
		}
		catch (BusinessException exception) {
			if (exception.status() != 404 && exception.status() != 503)
				throw exception;
			return Set.of();
		}
		catch (IllegalArgumentException exception) {
			return Set.of();
		}
	}

}
