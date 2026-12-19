package io.ontoaxis.aip.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import io.ontoaxis.aip.dto.AgentEvalCaseDTO;
import io.ontoaxis.aip.dto.AgentEvalResultDTO;
import io.ontoaxis.aip.dto.AgentEvalRunDTO;
import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.aip.dto.AiLogicBlockDTO;
import io.ontoaxis.aip.dto.EvalLayerDTO;
import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.dto.AiLogicEvalCaseDTO;
import io.ontoaxis.aip.dto.AiLogicEvalDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用正式 AI 函数检查最终结果或中间块。输入和返回值只在当前调用中参与判定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AiLogicEvalService {

	private final EvalSourceService sources;

	private final EvalGraderService graders;

	private static final SafeLogger LOG = SafeLogger.getLogger(AiLogicEvalService.class);

	private final AiLogicEvalStorageService storage;

	private final AiLogicService definitions;

	private final AiLogicRunService functions;

	private final AiLogicExecutor executor;

	private final AiLogicTraceService traces;

	private final AgentAccess access;

	/**
	 * @param sources 按本人权限动态解析样本
	 * @param graders 模型和函数评估器
	 * @param storage 用例快照与结果写回
	 * @param definitions 固定发布版本
	 * @param executor 整组预检模型授权与输入绑定
	 * @param functions 正式函数执行
	 * @param traces 含失败步骤的节点轨迹
	 * @param access 运行授权复核
	 */
	public AiLogicEvalService(AiLogicExecutor executor, EvalSourceService sources, EvalGraderService graders,
			AiLogicEvalStorageService storage, AiLogicService definitions, AiLogicRunService functions,
			AiLogicTraceService traces, AgentAccess access) {
		this.sources = sources;
		this.graders = graders;
		this.storage = storage;
		this.executor = executor;
		this.definitions = definitions;
		this.functions = functions;
		this.traces = traces;
		this.access = access;
	}

	/**
	 * @param actor 本人身份
	 * @param id 函数标识
	 * @return 当前测试集和最近的运行
	 */
	public AiLogicEvalDTO detail(AuthenticatedIdentity actor, String id) {
		return this.storage.loadLogicEvaluation(actor, id);
	}

	/**
	 * @param actor 当前负责人
	 * @param id 函数标识
	 * @param version 测试集预期修订
	 * @param release 绑定输入时的发布版本
	 * @param name 测试集名称
	 * @param cases 固定用例
	 * @return 新修订与历史
	 */
	public AiLogicEvalDTO save(AuthenticatedIdentity actor, String id, long version, long release, String name,
			List<AiLogicEvalCaseDTO> cases) {
		validate(actor, this.definitions.published(actor, id, release).definition(), cases, 0, true);
		var saved = this.storage.save(actor, id, version, release, name, cases);
		LOG.info("保存 AI 函数评估集 logic={} version={} cases={}", id, saved.version(), cases.size());
		return saved;
	}

	/**
	 * @param actor 运行发起人
	 * @param id 函数标识
	 * @param version 已确认的评估集修订
	 * @param release 已确认的函数发布版
	 * @param confirmed 是否确认外发
	 * @param pricePerCall 估算单价
	 * @param caseNumber 从一开始的用例序号，零代表全部
	 * @param graderConfirmed 单独确认模型裁判外发
	 * @param iterations 每例独立执行次数
	 * @return 本次评估的最新状态
	 */
	@Transactional(propagation = Propagation.NEVER)
	public AiLogicEvalDTO runLogicEvaluation(AuthenticatedIdentity actor, String id, long version, long release,
			boolean confirmed, BigDecimal pricePerCall, int caseNumber, int iterations, boolean graderConfirmed) {
		var suite = detail(actor, id);
		if (suite.version() != version || version == 0)
			throw new BusinessException(409, "AI_LOGIC_EVAL_STALE", "请先保存或刷新评估集");
		if (!confirmed || release <= 0 || caseNumber < 0 || caseNumber > suite.cases().size() || iterations < 1
				|| iterations > 3)
			throw new BusinessException(422, "AI_LOGIC_EVAL_INVALID", "请确认发布版、外发范围、用例和运行次数");
		var definition = this.definitions.published(actor, id, release).definition();
		validate(actor, definition, suite.cases(), caseNumber, graderConfirmed);
		return runSuite(actor, id, suite, release, pricePerCall, caseNumber, iterations, null);
	}

	/**
	 * @param actor 当前编辑者
	 * @param id 被测函数
	 * @param version 固定评估修订
	 * @param release 固定发布版
	 * @param name 实验名称
	 * @param layers 参与组合的模型步骤、模型和提示词
	 * @param price 估算单价
	 * @param iterations 迭代次数
	 * @param confirmed 确认所有组合的发送范围
	 * @param graderConfirmed 确认裁判外发
	 * @return 最近各组合结果
	 */
	@Transactional(propagation = Propagation.NEVER)
	public AiLogicEvalDTO experiment(AuthenticatedIdentity actor, String id, long version, long release, String name,
			List<EvalLayerDTO> layers, BigDecimal price, int iterations, boolean confirmed, boolean graderConfirmed) {
		this.access.require(actor, "aip:logic:read", "aip:logic:update", "aip:logic:execute");
		if (!confirmed || release < 1)
			throw new BusinessException(422, "EVAL_GRID_CONFIRM", "请先核对所有实验组合的外发范围");
		var suite = detail(actor, id);
		if (version != suite.version() || version == 0)
			throw new BusinessException(409, "AI_LOGIC_EVAL_STALE", "请先保存或刷新评估集");
		var grid = EvalVariant.grid(name, layers, suite.cases().size(), iterations);
		var definition = this.definitions.published(actor, id, release).definition();
		validate(actor, definition, suite.cases(), 0, graderConfirmed);
		for (var variant : grid)
			this.executor.validate(actor, variant.apply(definition));
		LOG.info("开始组合实验 logic={} experimentId={} combinations={}", id, grid.getFirst().experimentId(), grid.size());
		for (var variant : grid) {
			suite = runSuite(actor, id, suite, release, price, 0, iterations, variant);
		}
		return suite;
	}

	/** 一个组合保存一次结果，失败或撤权后不重试已完成的组合。 */
	private AiLogicEvalDTO runSuite(AuthenticatedIdentity actor, String id, AiLogicEvalDTO suite, long release,
			BigDecimal pricePerCall, int caseNumber, int iterations, EvalVariant variant) {
		String runId = UUID.randomUUID().toString();
		var started = Instant.now();
		List<AgentEvalResultDTO> results = new ArrayList<>();
		LOG.debug("准备 AI 函数评估 logic={} runId={} release={} caseNumber={} iterations={}", id, runId, release, caseNumber,
				iterations);
		for (int index = 1; index <= suite.cases().size(); index++) {
			if (caseNumber != 0 && caseNumber != index)
				continue;
			for (int iteration = 1; iteration <= iterations; iteration++) {
				results.add(evaluate(actor, id, release, suite.cases().get(index - 1), index, iteration, variant));
			}
		}
		this.access.require(actor, "aip:logic:read", "aip:logic:execute");
		if (variant != null)
			this.access.require(actor, "aip:logic:update");
		var saved = this.storage.append(actor, id,
				new AgentEvalRunDTO(runId, suite.version(), release, started, pricePerCall, results, caseNumber == 0,
						variant == null ? null : variant.experimentId(), variant == null ? null : variant.label(),
						variant == null ? List.of() : variant.parameters(), null));
		LOG.info("完成 AI 函数评估 logic={} runId={} count={}", id, runId, results.size());
		return saved;
	}

	/** 每次调用独立请求，不把权限或资源状态错误吞成用例失败。 */
	private AgentEvalResultDTO evaluate(AuthenticatedIdentity actor, String id, long release,
			AiLogicEvalCaseDTO original, int number, int iteration, EvalVariant variant) {
		var item = resolveEvaluationCase(actor, original);
		String request = UUID.randomUUID().toString();
		long start = System.nanoTime();
		String error = "";
		AgentRunTrace graderTrace = null;
		AgentEvalCriteria.TextMatch match = new AgentEvalCriteria.TextMatch(false, null);
		try {
			var answer = EvalSourceScope.call(this.sources, actor, item.source(),
					() -> variant == null
							? this.functions.runLogicFunction(actor, id, release, null, item.inputs(), true, request)
							: this.functions.experiment(actor, id, release, item.inputs(), request, variant));
			String actual = item.block().isEmpty() ? answer.value()
					: answer.steps()
						.stream()
						.filter(s -> s.name().equals(item.block()))
						.findFirst()
						.orElseThrow()
						.value();
			if (item.source() != null)
				this.sources.resolve(actor, item.source());
			graderTrace = new AgentRunTrace();
			match = this.graders.grade(actor, rule(item), actual, graderTrace);
			if (item.grader() != null && item.source() != null)
				this.sources.resolve(actor, item.source());
		}
		catch (BusinessException ex) {
			if (!AgentEvalCriteria.caseFailure(ex))
				throw ex;
			LOG.warn("AI 函数评估中断 logic={} requestId={} caseNumber={} iteration={} code={}", id, request, number,
					iteration, ex.code(), ex);
			error = ex.code();
		}
		long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
		var spans = this.traces.trace(actor, id, request).spans();
		var steps = spans.stream().map(AgentSpanDTO::kind).toList();
		var graderSpan = graderTrace == null ? null : graderTrace.snapshot().stream().findFirst().orElse(null);
		if (graderSpan != null) {
			steps = new ArrayList<>(steps);
			steps.add(graderSpan.kind());
		}
		int calls = AgentEvalCriteria.modelCalls(spans, graderSpan);
		String status = !error.isEmpty() ? "ERROR" : match.passed() ? "PASSED" : "FAILED";
		return new AgentEvalResultDTO(status, match.passed(), true, true, elapsed, calls, steps, request, number,
				iteration, match.score(), error, graderSpan);
	}

	/** 版本切换时在首个模型请求前校验整套输入和块绑定。 */
	private void validate(AuthenticatedIdentity actor, AiLogicDefinitionDTO definition, List<AiLogicEvalCaseDTO> cases,
			int selected, boolean confirmed) {
		var blocks = definition.blocks().stream().map(AiLogicBlockDTO::name).toList();
		var inputs = Set.copyOf(definition.inputs());
		for (int i = 0; i < cases.size(); i++) {
			if (selected != 0 && i + 1 != selected)
				continue;
			var item = resolveEvaluationCase(actor, cases.get(i));
			if (!item.inputs().keySet().equals(inputs) || !item.block().isEmpty() && !blocks.contains(item.block()))
				throw new BusinessException(422, "AI_LOGIC_EVAL_SIGNATURE", "请检查该版本的输入和评估步骤是否与用例一致");
			this.graders.validate(actor, rule(item), confirmed);
		}
	}

	/** 与助手共用文本评估，不引入助手的工具和引用判定。 */
	private static AgentEvalCaseDTO rule(AiLogicEvalCaseDTO item) {
		return new AgentEvalCaseDTO(item.name(), item.expected(), "", "", false, item.matchMode(), item.ignoreCase(),
				item.ignoreWhitespace(), item.threshold(), List.of(), "", 0, item.grader(), item.source());
	}

	/** 动态值不写入用例表，样本有变化须重新生成。 */
	private AiLogicEvalCaseDTO resolveEvaluationCase(AuthenticatedIdentity actor, AiLogicEvalCaseDTO item) {
		if (item.source() == null)
			return item;
		if (!item.inputs().isEmpty())
			throw new BusinessException(422, "EVAL_SOURCE_INPUT", "集合用例不能同时指定手动输入");
		if (!item.source().expectedProperty().isEmpty() && !item.expected().isEmpty())
			throw new BusinessException(422, "EVAL_SOURCE_INPUT", "映射预期属性后不能同时手动填写预期");
		var row = this.sources.resolve(actor, item.source());
		return new AiLogicEvalCaseDTO(item.name(), row.inputs(), item.block(),
				row.expected().isEmpty() ? item.expected() : row.expected(), item.matchMode(), item.ignoreCase(),
				item.ignoreWhitespace(), item.threshold(), item.grader(), item.source());
	}

}