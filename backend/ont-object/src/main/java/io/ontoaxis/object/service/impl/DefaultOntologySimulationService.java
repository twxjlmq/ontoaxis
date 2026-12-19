package io.ontoaxis.object.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.OntologyEditDTO;
import io.ontoaxis.object.dto.OntologyReadDTO;
import io.ontoaxis.object.security.CurrentObjectAuthorization;
import io.ontoaxis.object.service.ActionApprovalGate;
import io.ontoaxis.object.service.OntologySimulationService;

import org.springframework.stereotype.Service;

/**
 * 在场景事务外重新核对执行人、审核人和请求边界。只接受已发布动作和声明的参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultOntologySimulationService implements OntologySimulationService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultOntologySimulationService.class);

	private static final int MAX_STEPS = 32;

	private final CurrentObjectAuthorization authorization;

	private final ActionTransactionService actions;

	private final ActionApprovalGate approvals;

	private final OntologyScenarioTransactionService scenarios;

	/**
	 * @param authorization 登录状态及当前授权
	 * @param actions 已发布动作
	 * @param approvals 审核人资格复核
	 * @param scenarios 本体编辑及隔离读取事务
	 */
	public DefaultOntologySimulationService(CurrentObjectAuthorization authorization, ActionTransactionService actions,
			ActionApprovalGate approvals, OntologyScenarioTransactionService scenarios) {
		this.authorization = authorization;
		this.actions = actions;
		this.approvals = approvals;
		this.scenarios = scenarios;
	}

	@Override
	public <T> T isolated(AuthenticatedIdentity actor, Supplier<T> work) {
		return OntologySnapshot.isolated(actor, () -> {
			T result = work.get();
			Long start = revision(actor);
			if (start != null && this.scenarios.head(actor) != start)
				throw OntologySnapshot.changed();
			return result;
		});
	}

	@Override
	public Long revision(AuthenticatedIdentity actor) {
		OntologySnapshot scope = OntologySnapshot.current(actor);
		return scope == null ? null : scope.version();
	}

	@Override
	public void validateProperty(AuthenticatedIdentity actor, String typeId, long release, String property) {
		this.authorization.requireInstanceRead(actor);
		this.scenarios.validateProperty(actor, typeId, release, property);
	}

	@Override
	public List<ActionResultDTO> simulate(AuthenticatedIdentity actor, List<OntologyEditDTO> edits) {
		validateSimulationEdits(actor, edits, false);
		List<ActionResultDTO> results = this.scenarios.simulate(actor, edits);
		OntologySnapshot scope = OntologySnapshot.current(actor);
		if (scope != null)
			scope.stage(edits);
		LOG.debug("本体试算已回滚 steps={}", edits.size());
		return results;
	}

	@Override
	public void verify(AuthenticatedIdentity actor, List<OntologyEditDTO> edits, List<ActionResultDTO> expected,
			List<OntologyReadDTO> reads) {
		validateSimulationEdits(actor, edits, false);
		validateReads(edits, reads);
		if (!this.scenarios.verify(actor, edits, reads).equals(expected))
			throw new BusinessException(409, "ONTOLOGY_PREVIEW_CHANGED", "本体编辑结果已变化，请重新运行");
		LOG.debug("本体场景一致性复核完成 steps={} reads={}", edits.size(), reads.size());
	}

	/** 读取检查点只能落在有效步骤之间。 */
	private void validateReads(List<OntologyEditDTO> edits, List<OntologyReadDTO> reads) {
		if (reads.size() > MAX_STEPS || reads.stream()
			.anyMatch(read -> read.afterStep() < 0 || read.afterStep() > edits.size() || read.version() <= 0))
			throw invalid("请检查读取步骤和对象版本");

	}

	@Override
	public ObjectInstanceDTO read(AuthenticatedIdentity actor, List<OntologyEditDTO> edits, String typeId,
			String objectId, long expectedVersion) {
		validateSimulationEdits(actor, edits, false);
		if (expectedVersion < 0)
			throw invalid("预期对象版本不能小于零");
		ObjectInstanceDTO result = this.scenarios.read(actor, edits, typeId, objectId, expectedVersion);
		LOG.debug("场景读取已回滚 steps={} version={}", edits.size(), result.version());
		return result;
	}

	@Override
	public List<ActionResultDTO> commit(AuthenticatedIdentity actor, List<OntologyEditDTO> edits,
			List<ActionResultDTO> expected, List<OntologyReadDTO> reads, Long revision) {
		if (OntologySnapshot.current(actor) != null)
			throw invalid("模拟场景内不允许正式提交");
		validateSimulationEdits(actor, edits, true);
		if (edits.isEmpty() || expected.size() != edits.size())
			throw invalid("请先预览全部本体编辑");
		validateReads(edits, reads);
		LOG.info("核对本体编辑计划 requestId={} steps={} reads={}", edits.getFirst().request().requestId(), edits.size(),
				reads.size());
		return this.scenarios.commit(actor, edits, expected, reads, revision);
	}

	/**
	 * 限制单次重放成本，拒绝复用请求标识。试算仅校验审核资格，绝不产生审批。
	 * @param actor 当前执行人
	 * @param edits 顺序动作列表
	 * @param commit 正式提交时检查请求标识，试算时复核审批人资格
	 */
	private void validateSimulationEdits(AuthenticatedIdentity actor, List<OntologyEditDTO> edits, boolean commit) {
		if (edits.size() > MAX_STEPS)
			throw invalid("单次本体编辑不能超过 " + MAX_STEPS + " 步");
		if (edits.isEmpty()) {
			this.authorization.requireInstanceRead(actor);
			return;
		}
		this.authorization.requireActionExecution(actor);
		Set<String> requests = new HashSet<>();
		for (OntologyEditDTO edit : edits) {
			ActionRequestDTO request = edit.request();
			if (commit && !requests.add(UuidIdentifier.normalize(request.requestId())))
				throw invalid("每步动作必须使用独立请求标识");
			if (request.values().size() > 100 || request.values()
				.entrySet()
				.stream()
				.anyMatch(entry -> entry.getKey() == null || entry.getKey().isBlank() || entry.getKey().length() > 64
						|| entry.getValue() == null || entry.getValue().length() > 4000))
				throw invalid("请检查动作参数名、数量及长度");
			if (!commit) {
				ActionDefinitionDTO definition = this.actions.definition(actor, edit.actionId(), request.version(),
						false);
				this.approvals.requireReviewer(actor, definition.reviewer());
			}
		}
	}

	/**
	 * 仅返回受控的输入问题，不在日志中输出动作载荷。
	 * @param message 可公开的参数错误提示
	 * @return 动作计划输入错误
	 */
	private BusinessException invalid(String message) {
		return new BusinessException(422, "ONTOLOGY_PLAN_INVALID", message);
	}

}
