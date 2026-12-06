package io.ontoaxis.access.service.impl;

import io.ontoaxis.access.repository.AuthorizationWriteLock;
import io.ontoaxis.access.repository.IdentityMappingRepository;
import io.ontoaxis.access.service.AccessPage;
import io.ontoaxis.access.service.IdentityDirectoryService;
import io.ontoaxis.access.service.IdentityView;
import io.ontoaxis.access.service.RoleManagementService;
import io.ontoaxis.access.service.support.OidcIdentityProvider;
import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.security.identity.IdentityObservationService;
import io.ontoaxis.platform.security.permission.RequiresPermission;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.platform.web.PageRequest;

import org.springframework.transaction.annotation.Transactional;

/**
 * 登记经过验证的外部身份显示映射并提供受保护分页查询，不复制身份平台账号。
 * <p>
 * 登录回调遵守{@link IdentityObservationService}契约，管理查询仍经{@link RequiresPermission}鉴权。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultIdentityDirectoryService implements IdentityDirectoryService {

	private final IdentityMappingRepository identityMappingRepository;

	private final OidcIdentityProvider oidcIdentityProvider;

	private final AuthorizationWriteLock authorizationWriteLock;

	/**
	 * 装配此服务的明确协作者。
	 * @param identityMappingRepository 外部身份映射
	 * @param oidcIdentityProvider 可信当前身份及签发者解析
	 * @param authorizationWriteLock 授权变更事务锁与数据库可用性
	 */
	public DefaultIdentityDirectoryService(IdentityMappingRepository identityMappingRepository,
			OidcIdentityProvider oidcIdentityProvider, AuthorizationWriteLock authorizationWriteLock) {
		this.identityMappingRepository = identityMappingRepository;
		this.oidcIdentityProvider = oidcIdentityProvider;
		this.authorizationWriteLock = authorizationWriteLock;
	}

	/**
	 * 执行身份目录查询用例。
	 * @param q 按外部主体标识、用户名或姓名/昵称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量，一至一百
	 * @return 已登记外部身份的分页结果
	 */
	@Override
	@RequiresPermission(value = RoleManagementService.MANAGE_PERMISSION)
	public AccessPage<IdentityView> findIdentities(String q, int page, int size) {
		validatePagination(q, page, size);
		return this.identityMappingRepository.findIdentities(q, page, size);
	}

	/**
	 * 登记经过框架验证的最小身份映射，不改变角色或应用准入。
	 * @param identity 仅含可信签发者、稳定主体、登录用户名和姓名/昵称的身份
	 */
	@Override
	@Transactional
	public void observe(AuthenticatedIdentity identity) {
		if (!this.authorizationWriteLock.hasDataSource()
				|| !this.oidcIdentityProvider.isTrustedIssuer(identity.issuer())) {
			return;
		}
		if (identity.subject() == null || identity.subject().isBlank() || identity.subject().length() > 255
				|| identity.issuer().length() > 512 || identity.username() != null && identity.username().length() > 255
				|| identity.displayName() != null && identity.displayName().length() > 255) {
			invalidInput("身份信息超出限制");
		}
		this.identityMappingRepository.saveIdentityMapping(identity);
	}

	/**
	 * 限制搜索长度、分页大小及偏移范围。
	 * @param q 按外部主体标识、用户名或姓名/昵称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量，一至一百
	 */
	private void validatePagination(String q, int page, int size) {
		if (q == null || q.length() > 128 || page < 1 || page > PageRequest.MAX_PAGE || size < 1
				|| size > PageRequest.MAX_PAGE_SIZE) {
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
