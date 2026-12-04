package io.ontoaxis.access.service;

import io.ontoaxis.access.repository.AdministratorRepository;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 查询本枢管理员身份，并将首次授权和审计加入初始化事务。
 *
 * <p>
 * {@link AdministratorRepository} 负责本模块表；MANDATORY 防止授权脱离初始化状态事务独立提交。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public class DefaultAdministratorService implements AdministratorService {

	private final AdministratorRepository administratorRepository;

	/**
	 * 创建管理员授权服务。
	 * @param administratorRepository 管理员授权与审计持久边界
	 */
	public DefaultAdministratorService(AdministratorRepository administratorRepository) {
		this.administratorRepository = administratorRepository;
	}

	@Override
	public boolean isAdministrator(String issuer, String subject) {
		return this.administratorRepository.exists(issuer, subject);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void grantInitialAdministrator(String issuer, String subject) {
		this.administratorRepository.insertInitialGrant(issuer, subject);
	}

}
