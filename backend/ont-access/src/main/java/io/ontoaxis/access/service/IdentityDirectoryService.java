package io.ontoaxis.access.service;

import io.ontoaxis.access.repository.AuthorizationWriteLock;
import io.ontoaxis.access.repository.IdentityMappingRepository;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.identity.IdentityObservationService;
import io.ontoaxis.platform.web.BusinessException;

import org.springframework.transaction.annotation.Transactional;

/**
 * 登记经过验证的外部身份显示映射并提供受保护分页查询，不复制身份平台账号。
 * <p>
 * 登录回调遵守{@link IdentityObservationService}契约，管理查询仍经{@link AuthorizationService}鉴权。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class IdentityDirectoryService implements IdentityObservationService {

	private final IdentityMappingRepository identityMappingRepository;

	private final AuthorizationService authorizationService;

	private final OidcIdentityProvider oidcIdentityProvider;

	private final AuthorizationWriteLock authorizationWriteLock;

	/**
	 * 装配此服务的明确协作者。
	 * @param identityMappingRepository 外部身份映射
	 * @param authorizationService 实时权限门禁及授权写锁
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param authorizationWriteLock 授权变更事务锁与数据库可用性
	 */
	public IdentityDirectoryService(IdentityMappingRepository identityMappingRepository,
			AuthorizationService authorizationService, OidcIdentityProvider oidcIdentityProvider,
			AuthorizationWriteLock authorizationWriteLock) {
		this.identityMappingRepository = identityMappingRepository;
		this.authorizationService = authorizationService;
		this.oidcIdentityProvider = oidcIdentityProvider;
		this.authorizationWriteLock = authorizationWriteLock;
	}

	/**
	 * 执行身份目录查询用例。
	 * @param q 按外部主体标识或用户名匹配的搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量，一至一百
	 * @return 已登记外部身份的分页结果
	 */
	public AccessPage<IdentityView> findIdentities(String q, int page, int size) {
		this.authorizationService.requirePermission(RoleManagementService.MANAGE_PERMISSION);
		validatePagination(q, page, size);
		return this.identityMappingRepository.findIdentities(q, page, size);
	}

	/**
	 * 登记经过框架验证的最小身份映射，不改变角色或应用准入。
	 * @param identity 仅含可信签发者、稳定主体和显示用户名的身份
	 */
	@Override
	@Transactional
	public void observe(AuthenticatedIdentity identity) {
		if (!this.authorizationWriteLock.hasDataSource()
				|| !this.oidcIdentityProvider.isTrustedIssuer(identity.issuer())) {
			return;
		}
		if (identity.subject() == null || identity.subject().isBlank() || identity.subject().length() > 255
				|| identity.issuer().length() > 512
				|| identity.username() != null && identity.username().length() > 255) {
			invalidInput("身份信息超出限制");
		}
		this.identityMappingRepository.saveIdentityMapping(identity);
	}

	/**
	 * 限制搜索长度、分页大小及偏移范围。
	 * @param q 按外部主体标识或用户名匹配的搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量，一至一百
	 */
	private void validatePagination(String q, int page, int size) {
		if (q == null || q.length() > 128 || page < 1 || page > 100000 || size < 1 || size > 100) {
			invalidInput("分页或搜索条件不合法");
		}
	}

	/**
	 * 以统一输入错误拒绝非法命令。
	 * @param message 面向用户的输入错误说明
	 */
	private void invalidInput(String message) {
		throw new BusinessException(400, "INVALID_INPUT", message);
	}

}
