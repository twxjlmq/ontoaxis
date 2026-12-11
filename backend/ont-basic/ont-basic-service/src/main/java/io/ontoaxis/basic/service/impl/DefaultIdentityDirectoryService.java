package io.ontoaxis.basic.service.impl;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityObservationService;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.repository.IdentityMappingRepository;
import io.ontoaxis.basic.service.IdentityDirectoryService;

import org.springframework.transaction.annotation.Transactional;

/**
 * 登记经过验证的外部身份显示映射并提供受保护分页查询，不复制身份平台账号。
 * <p>
 * 登录回调遵守{@link IdentityObservationService}契约，管理查询的功能权限由HTTP入口负责。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@org.springframework.stereotype.Service
public class DefaultIdentityDirectoryService implements IdentityDirectoryService {

	private final IdentityMappingRepository identityMappingRepository;

	private final boolean databaseConfigured;

	/**
	 * 装配此服务的明确协作者。
	 * @param identityMappingRepository 外部身份映射
	 * @param entityManagerFactory 可缺省的业务实体工厂
	 */
	public DefaultIdentityDirectoryService(IdentityMappingRepository identityMappingRepository,
			java.util.Optional<jakarta.persistence.EntityManagerFactory> entityManagerFactory) {
		this.identityMappingRepository = identityMappingRepository;

		this.databaseConfigured = entityManagerFactory.isPresent();
	}

	/**
	 * 执行身份目录查询用例。
	 * @param q 按外部主体标识、用户名或姓名/昵称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量，一至一百
	 * @return 已登记外部身份的分页结果
	 */
	@Override
	public AccessPage<IdentityDTO> findIdentities(String q, int page, int size) {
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
		if (!this.databaseConfigured) {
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
