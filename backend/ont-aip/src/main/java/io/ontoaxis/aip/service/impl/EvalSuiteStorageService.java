package io.ontoaxis.aip.service.impl;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.ontoaxis.aip.dto.EvalSuiteDTO;
import io.ontoaxis.aip.dto.EvalSuiteDefinitionDTO;
import io.ontoaxis.aip.dto.EvalSuiteResultDTO;
import io.ontoaxis.aip.dto.EvalSuiteRunDTO;
import io.ontoaxis.aip.dto.EvalSuiteSummaryDTO;
import io.ontoaxis.aip.repository.impl.JooqEvalSuiteRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 查询时按当前授权限定套件范围，更新时同时校验原定义和新定义。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class EvalSuiteStorageService {

	private static final SafeLogger LOG = SafeLogger.getLogger(EvalSuiteStorageService.class);

	private final AgentAccess access;

	private final JooqEvalSuiteRepository repository;

	/**
	 * @param access 请求主体的有效授权
	 * @param repository 套件与执行历史
	 */
	public EvalSuiteStorageService(AgentAccess access, JooqEvalSuiteRepository repository) {
		this.access = access;
		this.repository = repository;
	}

	/**
	 * @param actor 当前主体
	 * @param keyword 名称
	 * @param page 页码
	 * @param size 每页数量
	 * @return 可见套件
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<EvalSuiteSummaryDTO> list(AuthenticatedIdentity actor, String keyword, int page, int size) {
		PageRequest.validateSearch(keyword, page, size);
		return this.repository.list(actor, visibleLogic(actor), keyword.strip(), page, size);
	}

	/**
	 * @param actor 当前主体
	 * @param id 套件标识
	 * @return 当前定义
	 */
	@Transactional(readOnly = true)
	public EvalSuiteDTO loadEvaluationSuite(AuthenticatedIdentity actor, String id) {
		return this.repository.loadEvaluationSuite(actor, id, visibleLogic(actor), false);
	}

	/**
	 * @param actor 当前主体
	 * @param id 套件标识
	 * @param page 页码
	 * @param size 每页数量
	 * @param runId 可选运行标识
	 * @return 同一快照内授权通过的运行历史
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<EvalSuiteRunDTO> history(AuthenticatedIdentity actor, String id, int page, int size,
			String runId) {
		PageRequest.validateSearch("", page, size);
		boolean logic = visibleLogic(actor);
		this.repository.loadEvaluationSuite(actor, id, logic, false);
		return this.repository.history(id, logic, page, size, runId);
	}

	private boolean visibleLogic(AuthenticatedIdentity actor) {
		return this.access.evaluationPermissions(actor).contains("aip:logic:read");
	}

	private EvalSuiteDTO lock(AuthenticatedIdentity actor, String id, long version, boolean logic) {
		var suite = this.repository.loadEvaluationSuite(actor, id, logic, true);
		if (version != suite.version()) {
			LOG.warn("套件提交冲突 suite={} requested={} current={}", id, version, suite.version());
			throw new BusinessException(409, "EVAL_SUITE_STALE", "评估套件已修改，请刷新后重试");
		}
		return suite;
	}

	/**
	 * @param actor 当前编辑人
	 * @param id 创建时为空
	 * @param version 期望修订号
	 * @param definition 待保存测试定义
	 * @return 已保存的套件
	 */
	@Transactional
	public EvalSuiteDTO save(AuthenticatedIdentity actor, String id, long version, EvalSuiteDefinitionDTO definition) {
		var permissions = this.access.evaluationPermissions(actor);
		boolean logic = permissions.contains("aip:logic:read");
		if (id == null) {
			if (version != 0)
				throw new BusinessException(422, "EVAL_SUITE_VERSION", "创建时版本必须为零");
			id = UUID.randomUUID().toString();
		}
		else {
			EvalSuiteRules.requireEdit(permissions, lock(actor, id, version, logic).definition());
		}
		EvalSuiteRules.requireEdit(permissions, definition);
		this.repository.save(actor, id, version, definition);
		LOG.info("保存评估套件 suite={} version={} targets={} metrics={}", id, version + 1, definition.targets().size(),
				definition.metrics().size());
		return this.repository.loadEvaluationSuite(actor, id, logic, false);
	}

	/**
	 * @param actor 当前编辑人
	 * @param id 套件标识
	 * @param version 已确认修订
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		var permissions = this.access.evaluationPermissions(actor);
		var suite = lock(actor, id, version, permissions.contains("aip:logic:read"));
		EvalSuiteRules.requireEdit(permissions, suite.definition());
		this.repository.save(actor, id, version, null);
		LOG.info("移除评估套件 suite={} version={}", id, version);
	}

	/**
	 * @param actor 运行人
	 * @param suite 启动时的快照
	 * @param started 开始时间
	 * @param fullSuite 是否选择全部目标且运行整套用例
	 * @param results 已完成的各次执行结果
	 * @return 仅当测试定义没有变化时追加运行记录
	 */
	@Transactional
	public EvalSuiteRunDTO append(AuthenticatedIdentity actor, EvalSuiteDTO suite, Instant started,
			List<EvalSuiteResultDTO> results, boolean fullSuite) {
		return this.repository.append(actor, lock(actor, suite.id(), suite.version(), visibleLogic(actor)), started,
				results, fullSuite);
	}

}
