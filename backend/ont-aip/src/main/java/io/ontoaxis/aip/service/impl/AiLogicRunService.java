package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.dto.AiLogicDetailDTO;
import io.ontoaxis.aip.dto.AiLogicEditDTO;
import io.ontoaxis.aip.dto.AiLogicResultDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 函数试跑及发布调用。只在编辑试跑使用客户端定义，外部推理不持有事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AiLogicRunService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AiLogicRunService.class);

	private final ExecutionTracer executionTracer;

	private final AgentAccess agentAccess;

	private final AiLogicOntology ontology;

	private static final ScopedValue<AiLogicOntology.Plan> CASE_PLAN = ScopedValue.newInstance();

	private final AiLogicService aiLogicService;

	private final AiLogicExecutor aiLogicExecutor;

	private final AiLogicTraceService aiLogicTraceService;

	/**
	 * @param executionTracer 跨模块执行追踪
	 * @param agentAccess 调用主体及权限
	 * @param aiLogicService 个人修订及发布版本
	 * @param aiLogicExecutor 有序步骤执行
	 * @param ontology 拟议编辑与确认
	 * @param aiLogicTraceService 记录请求及节点轨迹
	 */
	public AiLogicRunService(AgentAccess agentAccess, AiLogicService aiLogicService, AiLogicExecutor aiLogicExecutor,
			AiLogicTraceService aiLogicTraceService, AiLogicOntology ontology, ExecutionTracer executionTracer) {
		this.ontology = ontology;
		this.aiLogicTraceService = aiLogicTraceService;
		this.executionTracer = executionTracer;
		this.agentAccess = agentAccess;
		this.aiLogicService = aiLogicService;
		this.aiLogicExecutor = aiLogicExecutor;
	}

	/** 一个目标的一次迭代独占准备步骤与后续执行，不允许在评估作用域中申请提交凭据。 */
	<T> T scenario(AuthenticatedIdentity actor, Supplier<T> work) {
		var plan = new AiLogicOntology.Plan();
		return this.ontology.isolated(actor, () -> ScopedValue.where(CASE_PLAN, plan).call(() -> {
			T result = work.get();
			this.ontology.verify(actor, plan);
			return result;
		}));
	}

	/** 在目标开始前固定允许按用例列绑定的准备操作范围。 */
	void prepared() {
		CASE_PLAN.get().prepared();
	}

	/**
	 * @param actor 当前主体
	 * @param id 函数标识
	 * @param release 正式版本，试跑时为零
	 * @param draft 编辑器中尚未保存的配置，仅试跑时需要
	 * @param inputs 本次文本输入
	 * @param confirmed 是否已确认数据外发
	 * @return 已验证的结果与单步调试数据
	 */
	@Transactional(propagation = Propagation.NEVER)
	public AiLogicResultDTO runLogicFunction(AuthenticatedIdentity actor, String id, long release,
			AiLogicDefinitionDTO draft, Map<String, String> inputs, boolean confirmed) {
		return executeLogicRun(actor, id, release, draft, inputs, confirmed, null, null, false);
	}

	/**
	 * @param actor 当前主体
	 * @param id 函数标识
	 * @param release 正式版本，试跑时为零
	 * @param draft 仅试跑传入临时定义
	 * @param inputs 本次文本输入
	 * @param confirmed 是否已确认数据外发
	 * @param requestId 可选请求标识，由调用方串联失败诊断
	 * @return 经过外发和交付复核的本次执行结果
	 */
	@Transactional(propagation = Propagation.NEVER)
	public AiLogicResultDTO runLogicFunction(AuthenticatedIdentity actor, String id, long release,
			AiLogicDefinitionDTO draft, Map<String, String> inputs, boolean confirmed, String requestId) {
		return executeLogicRun(actor, id, release, draft, inputs, confirmed, requestId, null, false);
	}

	/**
	 * 显式申请正式版本体变更预览，拒绝任何临时配置。
	 * @param actor 当前用户
	 * @param id 函数标识
	 * @param release 正式发布版本
	 * @param inputs 本次输入
	 * @param confirmed 已确认外发
	 * @param requestId 运行标识
	 * @return 带有可选确认凭据的运行结果
	 */
	@Transactional(propagation = Propagation.NEVER)
	public AiLogicResultDTO prepare(AuthenticatedIdentity actor, String id, long release, Map<String, String> inputs,
			boolean confirmed, String requestId) {
		if (release <= 0)
			throw new BusinessException(422, "AI_LOGIC_CONFIRM", "仅正式版可以请求提交凭据");
		return executeLogicRun(actor, id, release, null, inputs, confirmed, requestId, null, true);
	}

	/**
	 * 在交付前再次验证函数发布版本及所有依赖，不重复调用模型。
	 * @param actor 当前用户
	 * @param id 函数标识
	 * @param release 正式发布版本
	 * @param requestId 预览运行标识
	 * @param token 一次性确认凭据
	 * @param confirmed 确认完成变更复核
	 * @return 正式提交的变更
	 */
	@Transactional(propagation = Propagation.NEVER)
	public List<AiLogicEditDTO> commit(AuthenticatedIdentity actor, String id, long release, String requestId,
			String token, boolean confirmed) {
		this.agentAccess.require(actor, "aip:logic:read", "aip:logic:execute");
		if (!confirmed || release <= 0)
			throw new BusinessException(422, "AI_LOGIC_CONFIRM", "请确认本次正式版变更");
		AiLogicDetailDTO snapshot = this.aiLogicService.published(actor, id, release);
		this.aiLogicExecutor.validate(actor, snapshot.definition());
		return this.ontology.commit(actor, snapshot.summary().id(), release, UuidIdentifier.normalize(requestId),
				token);
	}

	/** 仅由已完成整组校验的评估服务调用，不接受临时函数定义。 */
	AiLogicResultDTO experiment(AuthenticatedIdentity actor, String id, long release, Map<String, String> inputs,
			String requestId, EvalVariant variant) {
		return executeLogicRun(actor, id, release, null, inputs, true, requestId, variant, false);
	}

	/** 普通、试跑与实验使用同一调用授权、资源复核和轨迹。 */
	private AiLogicResultDTO executeLogicRun(AuthenticatedIdentity actor, String id, long release,
			AiLogicDefinitionDTO draft, Map<String, String> inputs, boolean confirmed, String requestId,
			EvalVariant variant, boolean prepare) {
		this.agentAccess.require(actor, "aip:logic:read", "aip:logic:execute");
		boolean preview = release == 0;
		if (!confirmed || release < 0 || preview != (draft != null) || prepare && CASE_PLAN.isBound()) {
			LOG.warn("AI 函数执行条件不满足 release={} confirmed={} draft={}", release, confirmed, draft != null);
			throw new BusinessException(422, "AI_LOGIC_CONFIRM", "请核对发布版本和数据外发范围，仅试跑可提交编辑中的配置");
		}
		if (preview || variant != null)
			this.agentAccess.require(actor, "aip:logic:update");
		AiLogicDetailDTO snapshot = preview ? this.aiLogicService.detail(actor, id, 0)
				: this.aiLogicService.published(actor, id, release);
		String key = snapshot.summary().id();
		String request = requestId == null ? UUID.randomUUID().toString() : UuidIdentifier.normalize(requestId);
		this.aiLogicTraceService.start(actor, key, release, request);
		return this.executionTracer.call(actor, "AI_LOGIC", key, release, request, () -> {
			LOG.info("开始运行 AI 函数 function={} release={} requestId={}", key, release, request);
			Runnable check = () -> {
				this.agentAccess.require(actor, "aip:logic:read", "aip:logic:execute");
				if (preview || variant != null)
					this.agentAccess.require(actor, "aip:logic:update");
				if (preview)
					this.aiLogicService.detail(actor, key, 0);
				else
					this.aiLogicService.published(actor, key, release);
			};
			AgentRunTrace trace = new AgentRunTrace();
			try {
				AiLogicDefinitionDTO definition = variant != null ? variant.apply(snapshot.definition())
						: preview ? draft : snapshot.definition();
				boolean isolated = prepare || CASE_PLAN.isBound()
						|| definition.blocks()
							.stream()
							.anyMatch(b -> "ACTION".equals(b.kind()) || "OBJECT_READ".equals(b.kind())
									|| "AGENT".equals(b.kind()) || !b.sets().isEmpty());
				AiLogicOntology.Plan plan = CASE_PLAN.orElse(new AiLogicOntology.Plan());
				AiLogicResultDTO result = trace.call("AI_LOGIC",
						variant != null ? "AI 函数实验" : preview ? "AI 函数试跑" : "AI 函数调用", root -> {
							AiLogicResultDTO answer = isolated
									? this.ontology.isolated(actor,
											() -> this.aiLogicExecutor.executeDefinition(actor, definition,
													Map.copyOf(inputs), check, trace, request, plan))
									: this.aiLogicExecutor.executeDefinition(actor, definition, Map.copyOf(inputs),
											check, trace, request);
							root.inputs = definition.inputs();
							root.output = definition.outputType() + " · " + answer.value().length() + " 字符";
							return answer;
						});
				if (prepare) {
					String token = this.ontology.remember(actor, key, release, request, plan);
					result = new AiLogicResultDTO(result.value(), result.steps(), request, result.edits(), token);
				}
				this.aiLogicTraceService.finish(actor, key, request, trace.snapshot());
				LOG.info("AI 函数运行完成 requestId={} steps={} elapsedMs={}", request, result.steps().size(),
						trace.elapsed());
				return result;
			}
			catch (RuntimeException failure) {
				String code = trace.failed(failure);
				LOG.warn("AI 函数运行失败 requestId={} code={} elapsedMs={}", request, code, trace.elapsed(), failure);
				try {
					this.aiLogicTraceService.finish(actor, key, request, trace.snapshot());
				}
				catch (RuntimeException cleanup) {
					LOG.error("无法保存 AI 函数失败轨迹 requestId={}", request, cleanup);
					failure.addSuppressed(cleanup);
				}
				throw failure;
			}
		});
	}

}
