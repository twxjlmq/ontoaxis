package io.ontoaxis.logic.service.impl;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicRunDTO;
import io.ontoaxis.logic.repository.impl.JooqLogicRunRepository;
import io.ontoaxis.logic.service.LogicRunReader;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 运行登记独立于调用方业务事务，失败或回滚时保留计算结论。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class LogicRunService implements LogicRunReader {

	private final JooqLogicRunRepository jooqLogicRunRepository;

	private final LogicCatalogService logicCatalogService;

	/**
	 * @param jooqLogicRunRepository 运行记录仓储
	 * @param logicCatalogService 校验当前归属和状态
	 */
	public LogicRunService(JooqLogicRunRepository jooqLogicRunRepository, LogicCatalogService logicCatalogService) {
		this.jooqLogicRunRepository = jooqLogicRunRepository;
		this.logicCatalogService = logicCatalogService;
	}

	@Override
	public LogicRunDTO detail(AuthenticatedIdentity actor, String runId) {
		return this.jooqLogicRunRepository.detail(actor, runId);
	}

	/**
	 * @param actor 执行身份
	 * @param policyVersion 权限快照指纹
	 * @param run 待登记摘要
	 * @return 已登记记录
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public LogicRunDTO append(AuthenticatedIdentity actor, String policyVersion, LogicRunDTO run) {
		return this.jooqLogicRunRepository.append(actor, policyVersion, run);
	}

	/**
	 * @param actor 当前负责人
	 * @param id 函数标识
	 * @param page 页码
	 * @param size 每页数量
	 * @return 运行历史
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<LogicRunDTO> list(AuthenticatedIdentity actor, String id, int page, int size) {
		PageRequest.validateSearch("", page, size);
		this.logicCatalogService.summary(actor, id);
		return this.jooqLogicRunRepository.list(actor, id, page, size);
	}

}
