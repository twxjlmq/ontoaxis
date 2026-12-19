package io.ontoaxis.aip.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.aip.dto.AgentEvalCaseDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.aip.dto.AgentEvalDTO;
import io.ontoaxis.aip.dto.AgentEvalResultDTO;
import io.ontoaxis.aip.dto.AgentEvalRunDTO;
import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.service.AgentFunctionGateway;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import org.springframework.stereotype.Service;

/**
 * 对单个正式版本逐条执行独立会话。仅保留检查结果，不保存模型正文或业务属性。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AgentEvalService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AgentEvalService.class);

	private final AgentAccess access;

	private final EvalSourceService sources;

	private final EvalGraderService graders;

	private final AgentEvalStorageService agentEvalStorageService;

	private final AgentFunctionGateway agentFunctionGateway;

	private final AgentRunStorageService agentRunStorageService;

	/**
	 * @param access 写回时重新核对目标授权
	 * @param sources 按本人权限动态解析样本
	 * @param graders 模型和函数评估器
	 * @param agentEvalStorageService 评估集及短事务写入
	 * @param agentRunStorageService 读取失败请求已落库的诊断信息
	 * @param agentFunctionGateway 正式版本只读调用
	 */
	public AgentEvalService(AgentAccess access, EvalSourceService sources, EvalGraderService graders,
			AgentEvalStorageService agentEvalStorageService, AgentFunctionGateway agentFunctionGateway,
			AgentRunStorageService agentRunStorageService) {
		this.access = access;
		this.sources = sources;
		this.graders = graders;
		this.agentRunStorageService = agentRunStorageService;
		this.agentEvalStorageService = agentEvalStorageService;
		this.agentFunctionGateway = agentFunctionGateway;
	}

	/**
	 * @param actor 当前负责人
	 * @param id 助手标识
	 * @return 本人评估集及历史结果
	 */
	public AgentEvalDTO detail(AuthenticatedIdentity actor, String id) {
		return this.agentEvalStorageService.loadAgentEvaluation(actor, id);
	}

	/**
	 * @param actor 当前负责人
	 * @param id 助手标识
	 * @param version 预期评估集版本，零表示首次保存
	 * @param name 评估集名称
	 * @param cases 有序的固定用例
	 * @return 保存后的测试集，禁止互相矛盾的工具断言
	 */
	public AgentEvalDTO save(AuthenticatedIdentity actor, String id, long version, String name,
			List<AgentEvalCaseDTO> cases) {
		if (cases.isEmpty() || cases.size() > 8 || name.indexOf(0) >= 0
				|| cases.stream()
					.anyMatch(item -> !item.requiredTool().isEmpty() && item.requiredTool().equals(item.forbiddenTool())
							|| List.of(item.question(), item.expected(), item.requiredTool(), item.forbiddenTool())
								.stream()
								.anyMatch(value -> value.indexOf(0) >= 0)))
			throw new BusinessException(422, "AGENT_EVAL_INVALID", "请检查用例字符、数量和工具要求");
		cases.forEach(item -> this.graders.validate(actor, resolveEvaluationCase(actor, item), true));
		var saved = this.agentEvalStorageService.save(actor, id, version, name, cases);
		LOG.info("保存助手评估集 agent={} version={} cases={}", id, saved.version(), cases.size());
		return saved;
	}

	/**
	 * 读取固定用例后释放数据库连接。每个用例独立校验调用权限，权限变化时立即终止。
	 * @param actor 当前负责人
	 * @param id 助手标识
	 * @param version 已确认的评估集修订
	 * @param release 启用为函数的助手正式版本
	 * @param confirmed 已确认提交用例内容
	 * @param pricePerCall 估算单价
	 * @param caseNumber 从一开始，零运行全部
	 * @param graderConfirmed 单独确认模型裁判外发
	 * @param iterations 每条用例执行次数
	 * @return 最近评估记录
	 */
	public AgentEvalDTO runAgentEvaluation(AuthenticatedIdentity actor, String id, long version, long release,
			boolean confirmed, BigDecimal pricePerCall, int caseNumber, int iterations, boolean graderConfirmed) {
		if (!confirmed)
			throw new BusinessException(422, "AGENT_EVAL_CONFIRM", "请核对用例和外发范围");
		var suite = detail(actor, id);
		if (version != suite.version() || suite.cases().isEmpty())
			throw new BusinessException(409, "AGENT_EVAL_STALE", "请先保存或刷新评估集");
		if (caseNumber < 0 || caseNumber > suite.cases().size() || iterations < 1 || iterations > 3)
			throw new BusinessException(422, "AGENT_EVAL_INVALID", "请检查用例序号和迭代次数");
		if (!this.agentFunctionGateway.describe(actor, id, release).enabled())
			throw new BusinessException(409, "AGENT_FUNCTION_DISABLED", "请先启用所选版本的只读函数");
		for (int index = 0; index < suite.cases().size(); index++) {
			if (caseNumber == 0 || index + 1 == caseNumber)
				this.graders.validate(actor, resolveEvaluationCase(actor, suite.cases().get(index)), graderConfirmed);
		}
		var results = new ArrayList<AgentEvalResultDTO>();
		var started = Instant.now();
		String runId = UUID.randomUUID().toString();
		LOG.debug("准备运行助手评估 agent={} release={} runId={} count={}", id, release, runId, suite.cases().size());
		for (int number = 1; number <= suite.cases().size(); number++) {
			if (caseNumber != 0 && caseNumber != number)
				continue;
			var saved = suite.cases().get(number - 1);
			for (int iteration = 1; iteration <= iterations; iteration++) {
				var item = resolveEvaluationCase(actor, saved);
				String requestId = UUID.randomUUID().toString();
				long start = System.nanoTime();
				AgentRunTrace graderTrace = null;
				try {
					var input = new AgentRunDTO(requestId, UUID.randomUUID().toString(), release, null, item.question(),
							List.of(), Map.of(), true, false, Map.of(), false);
					var answer = EvalSourceScope.call(this.sources, actor, item.source(),
							() -> this.agentFunctionGateway.invoke(actor, id, input));
					if (saved.source() != null)
						this.sources.resolve(actor, saved.source());
					graderTrace = new AgentRunTrace();
					var match = this.graders.grade(actor, item, answer.answer(), graderTrace);
					if (item.grader() != null && saved.source() != null)
						this.sources.resolve(actor, saved.source());
					long duration = elapsed(start);
					AgentSpanDTO graderSpan = graderTrace.snapshot().stream().findFirst().orElse(null);
					AgentEvalResultDTO result = AgentEvalCriteria.evaluate(item, answer, duration, number, iteration,
							match, graderSpan);
					results.add(result);
				}
				catch (BusinessException ex) {
					if (!AgentEvalCriteria.caseFailure(ex))
						throw ex;
					LOG.warn("助手评估调用失败 runId={} requestId={} caseNumber={} iteration={} code={}", runId, requestId,
							number, iteration, ex.code(), ex);
					long duration = elapsed(start);
					var spans = failedStages(actor, id, requestId);
					var stages = spans.stream().map(AgentSpanDTO::kind).toList();
					if (stages.isEmpty() && ex.status() == 422)
						throw ex;
					var graderSpan = graderTrace == null ? null
							: graderTrace.snapshot().stream().findFirst().orElse(null);
					if (graderSpan != null) {
						stages = new ArrayList<>(stages);
						stages.add(graderSpan.kind());
					}
					int calls = AgentEvalCriteria.modelCalls(spans, graderSpan);
					results.add(new AgentEvalResultDTO("ERROR", false, false, false, duration, calls, stages, requestId,
							number, iteration, null, ex.code(), graderSpan));
				}
			}
		}
		this.access.require(actor, "aip:agent:read", "aip:agent:execute", "system:llm-provider:execute");
		var run = new AgentEvalRunDTO(runId, version, release, started, pricePerCall, results, caseNumber == 0);
		var updated = this.agentEvalStorageService.append(actor, id, run);
		LOG.info("完成助手评估 agent={} release={} runId={} count={}", id, release, runId, results.size());
		return updated;
	}

	/**
	 * @param start 单调时钟起点，单位纳秒
	 * @return 端到端耗时毫秒
	 */
	private static long elapsed(long start) {
		return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
	}

	/**
	 * 失败也按真实模型调用阶段计数，校验尚未进入助手时可以没有轨迹。
	 * @param actor 当前发起人
	 * @param id 本人的助手
	 * @param requestId 本轮助手请求
	 * @return 本次尝试已经发生的阶段
	 */
	private List<AgentSpanDTO> failedStages(AuthenticatedIdentity actor, String id, String requestId) {
		try {
			return this.agentRunStorageService.trace(actor, id, requestId).spans();
		}
		catch (BusinessException ex) {
			if (!"AGENT_RUN_MISSING".equals(ex.code()))
				throw ex;
			LOG.debug("助手评估未产生运行轨迹 requestId={}", requestId);
			return List.of();
		}
	}

	/** 只在本次调用中使用映射的对象值。 */
	private AgentEvalCaseDTO resolveEvaluationCase(AuthenticatedIdentity actor, AgentEvalCaseDTO item) {
		if (item.source() == null)
			return item;
		if (!item.source().expectedProperty().isEmpty() && !item.expected().isEmpty())
			throw new BusinessException(422, "EVAL_SOURCE_INPUT", "映射预期属性后不能同时手动填写预期");
		var row = this.sources.resolve(actor, item.source());
		if (!row.inputs().keySet().equals(Set.of("question")) || !item.question().equals("集合样本 " + item.source().row()))
			throw new BusinessException(422, "EVAL_SOURCE_INPUT", "请绑定助手问题字段");
		return new AgentEvalCaseDTO(row.inputs().get("question"),
				row.expected().isEmpty() ? item.expected() : row.expected(), item.requiredTool(), item.forbiddenTool(),
				item.requireCitation(), item.matchMode(), item.ignoreCase(), item.ignoreWhitespace(), item.threshold(),
				item.toolOrder(), item.citationId(), item.citationPage(), item.grader(), item.source());
	}

}