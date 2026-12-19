package io.ontoaxis.aip.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.aip.dto.AiLogicBlockDTO;
import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.dto.AiLogicEditDTO;
import io.ontoaxis.aip.dto.AiLogicStepDTO;
import io.ontoaxis.aip.dto.EvalCaseDTO;
import io.ontoaxis.aip.dto.EvalMetricDTO;
import io.ontoaxis.aip.dto.EvalMetricResultDTO;
import io.ontoaxis.aip.dto.EvalPreparationDTO;
import io.ontoaxis.aip.dto.EvalSuiteResultDTO;
import io.ontoaxis.aip.dto.EvalTargetDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.aip.service.AgentFunctionGateway;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Component;

/**
 * 同一目标每次迭代只调用一次。实际输出仅在本次执行内提供给独立指标，结果中不复制业务值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public final class EvalSuiteEvaluator {

	private static final SafeLogger LOG = SafeLogger.getLogger(EvalSuiteEvaluator.class);

	private final AgentAccess access;

	private final AiLogicService definitions;

	private final AiLogicExecutor executor;

	private final AiLogicRunService functions;

	private final AiLogicTraceService traces;

	private final AgentFunctionGateway agents;

	private final AgentRunStorageService agentRuns;

	private final EvalGraderService graders;

	EvalSuiteEvaluator(AgentAccess access, AiLogicService definitions, AiLogicExecutor executor,
			AiLogicRunService functions, AiLogicTraceService traces, AgentFunctionGateway agents,
			AgentRunStorageService agentRuns, EvalGraderService graders) {
		this.access = access;
		this.definitions = definitions;
		this.executor = executor;
		this.functions = functions;
		this.traces = traces;
		this.agents = agents;
		this.agentRuns = agentRuns;
		this.graders = graders;
	}

	/** 预先检查每个选中目标的完整签名、依赖和评分规则，避免运行到一半才发现无效映射。 */
	void validate(AuthenticatedIdentity actor, EvalTargetDTO target, List<EvalMetricDTO> metrics,
			List<EvalCaseDTO> cases, boolean running, boolean confirmed) {
		validateTarget(actor, target, metrics, running);
		for (var item : cases) {
			if (metrics.isEmpty() && (item.scenario() == null || item.scenario().expected().isEmpty()))
				throw EvalSuiteRules.invalid("每个目标和用例必须至少有一项有效指标或隔离场景");
			EvalScenario scene = scenario(item);
			if (scene != null && scene.ontology() && !item.scenario().expected().isEmpty()
					&& (!"LOGIC".equals(target.kind())
							|| this.definitions.published(actor, target.resourceId(), target.release())
								.definition()
								.blocks()
								.stream()
								.noneMatch(block -> "ACTION".equals(block.kind()))))
				throw new BusinessException(422, "EVAL_SCENARIO", "本体场景需要包含动作步骤的 AI 函数");
			var values = EvalSuiteRules.columns(item, scene);
			EvalSuiteRules.inputs(target, values);
			if (item.scenario() != null && item.scenario().preparation() != null)
				validatePreparation(actor, item.scenario().preparation(), values, running);
			for (var metric : metrics)
				this.graders.validate(actor, EvalSuiteRules.rule(metric, values), confirmed);
		}
	}

	/** 目标授权和启用状态可能在两次裁判调用之间变化。 */
	void validateTarget(AuthenticatedIdentity actor, EvalTargetDTO target, List<EvalMetricDTO> metrics,
			boolean running) {
		this.access.require(actor, "aip:agent:read");
		String id = target.resourceId();
		if ("LOGIC".equals(target.kind())) {
			this.access.require(actor, "aip:logic:read");
			var definition = this.definitions.published(actor, id, target.release()).definition();
			if (running) {
				this.access.require(actor, "aip:logic:execute");
				this.executor.validate(actor, definition);
			}
			var blocks = definition.blocks().stream().map(AiLogicBlockDTO::name).toList();
			if (!target.bindings().keySet().equals(Set.copyOf(definition.inputs()))
					|| metrics.stream().anyMatch(m -> !m.block().isEmpty() && !blocks.contains(m.block())))
				throw EvalSuiteRules.invalid("请核对函数发布版本、参数映射和指标对应的中间步骤");
		}
		else {
			var function = running ? this.agents.validateForAutomation(actor, id, target.release())
					: this.agents.describe(actor, id, target.release());
			if (!function.enabled() || !target.bindings().keySet().equals(Set.of("question"))
					|| metrics.stream().anyMatch(m -> !m.block().isEmpty()))
				throw EvalSuiteRules.invalid("请启用助手只读函数，映射问题列并使用最终输出评分");
		}

	}

	/** 只允许发布版的本体动作和本地取值，避免准备阶段产生额外模型请求。 */
	private void validatePreparation(AuthenticatedIdentity actor, EvalPreparationDTO preparation,
			Map<String, String> values, boolean running) {
		this.access.require(actor, "aip:logic:read");
		if (!EvalSuiteRules.name(preparation.resourceId(), 64) || preparation.release() <= 0
				|| preparation.bindings().size() > 12)
			throw EvalSuiteRules.invalid("请选择准备函数发布版并检查参数");
		AiLogicDefinitionDTO definition = this.definitions
			.published(actor, preparation.resourceId(), preparation.release())
			.definition();
		Set<String> allowed = Set.of("VARIABLE", "CONDITION", "ACTION", "OBJECT_READ");
		if (!preparation.bindings().keySet().equals(Set.copyOf(definition.inputs()))
				|| definition.blocks().stream().noneMatch(block -> "ACTION".equals(block.kind()))
				|| definition.blocks().stream().anyMatch(block -> !allowed.contains(block.kind())))
			throw EvalSuiteRules.invalid("准备函数须含动作，只能使用变量、条件、动作和对象属性读取，并按签名映射输入");
		EvalSuiteRules.inputs(preparationTarget(preparation), values);
		if (running) {
			this.access.require(actor, "aip:logic:execute");
			this.executor.validate(actor, definition);
		}
	}

	/** 复用目标输入列映射规则。 */
	private static EvalTargetDTO preparationTarget(EvalPreparationDTO p) {
		return new EvalTargetDTO("准备函数", "LOGIC", p.resourceId(), p.release(), p.bindings());
	}

	private static EvalScenario scenario(EvalCaseDTO item) {
		return item.scenario() == null ? null : EvalScenario.prepare(item.scenario());
	}

	/** 每次重新准备场景与会话，目标错误不会被解释为反向指标通过。 */
	EvalSuiteResultDTO evaluate(AuthenticatedIdentity actor, EvalTargetDTO target, List<EvalMetricDTO> metrics,
			EvalCaseDTO item, int number, int iteration) {
		if (item.scenario() != null && item.scenario().preparation() != null)
			return this.functions.scenario(actor,
					() -> evaluateCase(actor, target, metrics, item, number, iteration, item.scenario().preparation()));
		return evaluateCase(actor, target, metrics, item, number, iteration, null);
	}

	/** 准备失败不执行目标。准备与目标分别保留轨迹，任何路径均不能领取提交凭据。 */
	private EvalSuiteResultDTO evaluateCase(AuthenticatedIdentity actor, EvalTargetDTO target,
			List<EvalMetricDTO> metrics, EvalCaseDTO item, int number, int iteration, EvalPreparationDTO preparation) {
		var scene = scenario(item);
		String preparationRequest = preparation == null ? null : UUID.randomUUID().toString();
		boolean prepared = preparation == null;
		var values = EvalSuiteRules.columns(item, scene);
		var inputs = EvalSuiteRules.inputs(target, values);
		var request = UUID.randomUUID().toString();
		long start = System.nanoTime();
		boolean logic = "LOGIC".equals(target.kind());
		List<EvalMetricResultDTO> results = new ArrayList<>();
		String error = "";
		BusinessException failure = null;
		LOG.trace("开始目标评估 requestId={} kind={} caseNumber={} iteration={}", request, target.kind(), number, iteration);
		try {
			if (preparation != null) {
				validatePreparation(actor, preparation, values, true);
				this.functions.runLogicFunction(actor, preparation.resourceId(), preparation.release(), null,
						EvalSuiteRules.inputs(preparationTarget(preparation), values), true, preparationRequest);
				this.functions.prepared();
				prepared = true;
			}
			String output;
			List<AiLogicEditDTO> edits = List.of();
			Map<String, String> steps;
			if (logic) {
				var answer = this.functions.runLogicFunction(actor, target.resourceId(), target.release(), null, inputs,
						true, request);
				output = answer.value();
				edits = answer.edits();
				steps = answer.steps().stream().collect(Collectors.toMap(AiLogicStepDTO::name, AiLogicStepDTO::value));
			}
			else {
				var input = new AgentRunDTO(request, UUID.randomUUID().toString(), target.release(), null,
						inputs.get("question"), List.of(), Map.of(), true, false, Map.of(), false);
				output = this.agents.invoke(actor, target.resourceId(), input).answer();
				steps = Map.of();
			}
			for (var metric : metrics) {
				if (metric.grader() != null)
					validateTarget(actor, target, metrics, true);
				var actual = metric.block().isEmpty() ? output : steps.get(metric.block());
				results.add(grade(actor, metric, actual, values, request));
			}
			if (scene != null && !item.scenario().expected().isEmpty()) {
				boolean passed = scene.ontology() ? scene.evaluateEdits(edits) : scene.evaluate(output);
				results.add(new EvalMetricResultDTO("隔离场景", passed ? "PASSED" : "FAILED", null, "", null));
			}
		}
		catch (BusinessException ex) {
			boolean scenarioError = "EVAL_SCENARIO_OUTPUT".equals(ex.code());
			if (!scenarioError && !AgentEvalCriteria.caseFailure(ex))
				throw ex;
			failure = ex;
			error = ex.code();
			if (scenarioError || scene != null && scene.ontology())
				results.add(new EvalMetricResultDTO("隔离场景", "ERROR", null, error, null));
			LOG.warn("目标执行或场景模拟失败 requestId={} code={}", request, error, ex);
		}
		List<AgentSpanDTO> spans;
		try {
			if (!prepared)
				spans = this.traces.trace(actor, preparation.resourceId(), preparationRequest).spans();
			else
				spans = logic ? this.traces.trace(actor, target.resourceId(), request).spans()
						: this.agentRuns.trace(actor, target.resourceId(), request).spans();
		}
		catch (BusinessException traceError) {
			// 在运行记录建立前即失败时保留原始异常，撤权或其他查询异常仍应立即终止。
			if (failure != null && Set.of("AI_LOGIC_RUN_MISSING", "AGENT_RUN_MISSING").contains(traceError.code()))
				throw failure;
			throw traceError;
		}
		int calls = AgentEvalCriteria.modelCalls(spans, null);
		boolean passed = true;
		for (var result : results) {
			calls += AgentEvalCriteria.modelCalls(List.of(), result.graderSpan());
			if (error.isEmpty() && !result.errorCode().isEmpty())
				error = result.errorCode();
			passed &= "PASSED".equals(result.status());
		}
		String status = !error.isEmpty() ? "ERROR" : passed ? "PASSED" : "FAILED";
		return new EvalSuiteResultDTO(target, number, iteration, status,
				TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), calls, prepared ? request : "", error,
				results, scene == null ? List.of() : scene.changes(),
				preparation == null ? null : preparation.resourceId(), preparationRequest);
	}

	/** 每个评估器独立记录异常及模型调用，不提前短路其余检查。 */
	private EvalMetricResultDTO grade(AuthenticatedIdentity actor, EvalMetricDTO metric, String actual,
			Map<String, String> values, String request) {
		var trace = new AgentRunTrace();
		String status;
		String error = "";
		Double score = null;
		try {
			var rule = EvalSuiteRules.rule(metric, values);
			var match = this.graders.grade(actor, rule, actual, trace);
			score = match.score();
			status = match.passed() == metric.goal() ? "PASSED" : "FAILED";
		}
		catch (BusinessException ex) {
			if (!AgentEvalCriteria.caseFailure(ex))
				throw ex;
			LOG.warn("评估指标执行失败 requestId={} mode={} code={}", request, metric.matchMode(), ex.code(), ex);
			status = "ERROR";
			error = ex.code();
		}
		return new EvalMetricResultDTO(metric.name(), status, score, error,
				trace.snapshot().stream().findFirst().orElse(null));
	}

}
