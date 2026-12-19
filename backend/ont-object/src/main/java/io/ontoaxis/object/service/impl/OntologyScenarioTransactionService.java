package io.ontoaxis.object.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.dto.GraphCheckpointDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.OntologyEditDTO;
import io.ontoaxis.object.dto.OntologyReadDTO;
import io.ontoaxis.object.repository.impl.JooqActionRunRepository;
import io.ontoaxis.object.repository.impl.JooqGraphProjectionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

/**
 * 每次试算先把独立事务标记为只能回滚，再按正式规则修改当前快照。对象、关联、动作凭证和事件 均使用同一 PG 连接。这里不调用审批提交、失败补记、模型或图库。
 * <p>
 * 由 {@link DefaultOntologySimulationService} 完成发起人复核后调用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class OntologyScenarioTransactionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(OntologyScenarioTransactionService.class);

	private final ActionTransactionService actions;

	private final ActionMutationService mutations;

	private final JooqActionRunRepository runs;

	private final JooqGraphProjectionRepository projection;

	/**
	 * @param actions 动作定义与版本
	 * @param mutations 本体变更规则
	 * @param runs 命令幂等凭证
	 * @param projection PostgreSQL 本体事件水位
	 */
	public OntologyScenarioTransactionService(ActionTransactionService actions, ActionMutationService mutations,
			JooqActionRunRepository runs, JooqGraphProjectionRepository projection) {
		this.projection = projection;
		this.actions = actions;
		this.mutations = mutations;
		this.runs = runs;
	}

	/**
	 * 直接读取与 PG 写入同事务提交的事件序号，不依赖 Neo4j 或异步投影进度。
	 * @param actor 当前执行人
	 * @return 已提交的本体数据版本
	 */
	@Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
	public long head(AuthenticatedIdentity actor) {
		return readHead(actor);
	}

	/** 在重放或正式提交事务内读取相同的可重复读快照。 */
	private long readHead(AuthenticatedIdentity actor) {
		GraphCheckpointDTO checkpoint = this.projection.checkpoint(actor);
		return checkpoint == null ? 0 : checkpoint.head();
	}

	/**
	 * 仅在对象模块内调用既有受权查询，不在此事务内执行函数或模型。
	 * @param actor 当前主体
	 * @param edits 已模拟动作
	 * @param query 只读对象或关联查询
	 * @param <T> 查询结果类型
	 * @return 按稳定标识返回的场景数据
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
	public <T> T query(AuthenticatedIdentity actor, List<OntologyEditDTO> edits, Function<OntologyScenario, T> query) {
		TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
		OntologyScenario scenario = new OntologyScenario();
		replay(actor, edits, scenario, List.of());
		return query.apply(scenario);
	}

	/** 版本和属性必须与当前可见的本体同时匹配。 */
	@Transactional(readOnly = true)
	public void validateProperty(AuthenticatedIdentity actor, String typeId, long release, String property) {
		this.mutations.validateProperty(actor, typeId, release, property);
	}

	/**
	 * @param actor 已授权发起人
	 * @param edits 待重放步骤
	 * @return 以稳定别名表示的各步结果
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
	public List<ActionResultDTO> simulate(AuthenticatedIdentity actor, List<OntologyEditDTO> edits) {
		TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
		return replay(actor, edits, new OntologyScenario(), List.of());
	}

	/**
	 * 交付前在同一个可重复读快照中检查读写交错的原始次序，全程只回滚。
	 * @param actor 已授权主体
	 * @param edits 场景动作
	 * @param reads 每个读取点的对象和版本
	 * @return 用于比对的场景结果
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
	public List<ActionResultDTO> verify(AuthenticatedIdentity actor, List<OntologyEditDTO> edits,
			List<OntologyReadDTO> reads) {
		TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
		return replay(actor, edits, new OntologyScenario(), reads);
	}

	/**
	 * @param actor 已授权发起人
	 * @param edits 读取前的全部编辑
	 * @param typeId 类型标识
	 * @param objectId 对象标识或步骤引用
	 * @param expectedVersion 场景内版本，零为读取最新值
	 * @return 仅包含可见属性的场景对象
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
	public ObjectInstanceDTO read(AuthenticatedIdentity actor, List<OntologyEditDTO> edits, String typeId,
			String objectId, long expectedVersion) {
		TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
		OntologyScenario scenario = new OntologyScenario();
		replay(actor, edits, scenario, List.of());
		String resolvedId = scenario.objectId(objectId);
		ObjectInstanceDTO instance = this.mutations.read(actor, typeId, resolvedId, expectedVersion, false);
		return scenario.preview(instance);
	}

	/**
	 * 仅在已标记回滚的事务内使用临时请求标识重放，不保留审核记录。
	 * @param actor 当前执行人
	 * @param edits 待试算动作
	 * @param reads 各步对象版本快照
	 * @param scenario 保存本次重放的步骤结果
	 * @return 按步骤顺序返回的预览
	 */
	private List<ActionResultDTO> replay(AuthenticatedIdentity actor, List<OntologyEditDTO> edits,
			OntologyScenario scenario, List<OntologyReadDTO> reads) {
		OntologySnapshot scope = OntologySnapshot.current(actor);
		if (scope != null)
			scope.observe(readHead(actor));
		verifyReads(actor, scenario, reads, 0);
		List<ActionResultDTO> previews = new ArrayList<>();
		for (OntologyEditDTO edit : edits) {
			ActionRequestDTO request = scenario.resolve(edit.request(), true, edit.preparedSteps());
			ActionDefinitionDTO definition = this.actions.definition(actor, edit.actionId(), request.version(), true);
			ActionResultDTO result = scope == null ? applyScenarioAction(actor, edit.actionId(), definition, request)
					: scope.replay(previews.size(),
							() -> applyScenarioAction(actor, edit.actionId(), definition, request));
			previews.add(scenario.record(definition.effect(), request, result));
			verifyReads(actor, scenario, reads, previews.size());
		}
		return List.copyOf(previews);
	}

	/**
	 * 只能重试已经完整成功的计划，不能将已生效步骤与新命令混合执行。
	 * @param actor 已授权发起人
	 * @param edits 已确认命令
	 * @param expected 试算结果
	 * @param reads 试算依赖的对象版本
	 * @param revision 预览所用的正式数据版本，未启用跨步骤快照时为空
	 * @return 正式执行结果
	 */
	@Transactional(isolation = Isolation.REPEATABLE_READ)
	public List<ActionResultDTO> commit(AuthenticatedIdentity actor, List<OntologyEditDTO> edits,
			List<ActionResultDTO> expected, List<OntologyReadDTO> reads, Long revision) {
		boolean changed = revision != null && readHead(actor) != revision;
		OntologyScenario scenario = new OntologyScenario();
		boolean retry = false;
		for (int index = 0; index < edits.size(); index++) {
			OntologyEditDTO edit = edits.get(index);
			ActionRequestDTO request = scenario.resolve(edit.request(), false, edit.preparedSteps());
			ActionDefinitionDTO definition = this.actions.definition(actor, edit.actionId(), request.version(), true);
			if (!definition.reviewer().isEmpty()) {
				LOG.warn("本体编辑需要独立审批 actionId={} step={}", edit.actionId(), index + 1);
				throw new BusinessException(422, "ONTOLOGY_REVIEW_REQUIRED", "需人工审核的动作请单独提交审批");
			}
			ActionRunDTO prior = this.runs.replay(actor, edit.actionId(), request).orElse(null);
			if (index == 0) {
				retry = prior != null;
				if (changed && !retry)
					throw OntologySnapshot.changed();
			}
			if (retry != (prior != null) || prior != null && !"SUCCEEDED".equals(prior.status()))
				throw conflict();
			ActionResultDTO result;
			if (retry)
				result = prior.result();
			else {
				verifyReads(actor, scenario, reads, index);
				result = applyScenarioAction(actor, edit.actionId(), definition, request);
				this.runs.finish(actor, request.requestId(), "SUCCEEDED", "执行成功", result);
			}
			if (result == null || !scenario.record(definition.effect(), request, result).equals(expected.get(index))) {
				LOG.warn("本体编辑预览已失效 requestId={} step={}", request.requestId(), index + 1);
				throw new BusinessException(409, "ONTOLOGY_PREVIEW_CHANGED", "本体编辑结果已变化，请重新预览");
			}
		}
		if (!retry)
			verifyReads(actor, scenario, reads, edits.size());
		LOG.debug("本体编辑计划核对完成 steps={} retry={}", edits.size(), retry);
		return scenario.results();
	}

	/**
	 * 只调用参与当前事务的变更规则，审批门禁及失败审计不属于试算。
	 * @param actor 当前执行人
	 * @param actionId 动作标识
	 * @param definition 已核对版本的定义
	 * @param request 已解析标识及版本的动作命令
	 * @return 当前事务内的实际变更
	 */
	private ActionResultDTO applyScenarioAction(AuthenticatedIdentity actor, String actionId,
			ActionDefinitionDTO definition, ActionRequestDTO request) {
		this.mutations.validateScenario(actor, definition);
		if (!this.runs.insert(actor, actionId, request, "PENDING", "执行中"))
			throw conflict();
		return this.mutations.apply(actor, definition, request, false);
	}

	/**
	 * 按原先读取时机校验版本，不能将编辑前读取的版本与编辑后的版本直接比较。
	 * @param actor 当前执行人
	 * @param scenario 本次变更的步骤索引
	 * @param reads 全部读取记录
	 * @param step 已执行的变更数
	 */
	private void verifyReads(AuthenticatedIdentity actor, OntologyScenario scenario, List<OntologyReadDTO> reads,
			int step) {
		for (OntologyReadDTO read : reads)
			if (read.afterStep() == step)
				this.mutations.read(actor, read.typeId(), scenario.objectId(read.objectId()), read.version(), true);
	}

	/**
	 * 不将其他请求的结果当成本轮计划执行结果。
	 * @return 请求标识冲突
	 */
	private BusinessException conflict() {
		return new BusinessException(409, "ACTION_REQUEST_CONFLICT", "本体编辑请求已被使用，请核对动作历史");
	}

}
