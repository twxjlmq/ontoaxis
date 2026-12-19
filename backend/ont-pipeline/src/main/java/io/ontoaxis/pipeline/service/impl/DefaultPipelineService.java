package io.ontoaxis.pipeline.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.QueryResultDTO;
import io.ontoaxis.dataconnection.service.DataConnectionService;
import io.ontoaxis.pipeline.compiler.CompiledFlow;
import io.ontoaxis.pipeline.compiler.FlowCompiler;
import io.ontoaxis.pipeline.dto.FlowDetailDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.ontoaxis.pipeline.dto.FlowPreviewDTO;
import io.ontoaxis.pipeline.dto.PipelineDeploymentDTO;
import io.ontoaxis.pipeline.dto.PipelinePlanDTO;
import io.ontoaxis.pipeline.dto.PipelineQueryDTO;
import io.ontoaxis.pipeline.dto.PipelineResultDTO;
import io.ontoaxis.pipeline.dto.PublishedFlowDTO;
import io.ontoaxis.pipeline.repository.impl.JooqFlowRepository;
import io.ontoaxis.pipeline.service.PipelineService;

import org.springframework.stereotype.Service;

/**
 * 编译和执行受控规则。读取来源、校验及执行都在本地事务外，提交版本时使用保存版本作比较。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultPipelineService implements PipelineService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultPipelineService.class);

	private final DataConnectionService dataConnectionService;

	private final JooqFlowRepository flowRepository;

	private final TextModelGateway models;

	private final DataReadProperties dataReadProperties;

	private final FlowCatalogService flowCatalogService;

	/** 依赖本模块部署仓储和接入层公开的只读接口。 */
	public DefaultPipelineService(DataConnectionService dataConnectionService, JooqFlowRepository flowRepository,
			FlowCatalogService flowCatalogService, Optional<TextModelGateway> models,
			DataReadProperties dataReadProperties) {
		this.dataReadProperties = dataReadProperties;
		this.models = models.orElse(null);
		this.dataConnectionService = dataConnectionService;
		this.flowRepository = flowRepository;
		this.flowCatalogService = flowCatalogService;
	}

	@Override
	public PipelineDeploymentDTO prepare(AuthenticatedIdentity actor, String id, long version) {
		FlowDetailDTO draft = this.flowRepository.draft(actor, id);
		if (version != draft.version())
			throw new BusinessException(409, "FLOW_CHANGED", "管道已变更，请重新加载");
		List<FlowNodeDTO> graph = FlowBindings.resolve(draft.nodes());
		FlowCompiler.validateGraph(graph);
		var outputs = new ArrayList<PipelineDeploymentDTO.Output>();
		var names = new HashSet<String>();
		for (var node : graph) {
			if (!"OUTPUT".equals(node.kind()))
				continue;
			String name = node.label() == null || node.label().isBlank() ? draft.name() : node.label().strip();
			if (name.length() > 100 || !names.add(name.toLowerCase(Locale.ROOT)))
				throw new BusinessException(422, "INVALID_OUTPUT", "每个输出需要不同的数据集名称，且不能超过 100 个字符");
			CompiledFlow compiled = compiler(actor, true).compileOutput(graph, node.id());
			this.dataConnectionService.validate(actor, compiled.sources(), compiled.readSql(), compiled.parameters());
			var plan = compiled.plan(id, draft.publishedVersion() + 1, draft.name(), node.id());
			outputs.add(new PipelineDeploymentDTO.Output(name, plan));
		}
		LOG.debug("管道部署校验通过 flowId={} version={} outputs={}", id, version, outputs.size());
		return new PipelineDeploymentDTO(version, outputs);
	}

	@Override
	public void deploy(AuthenticatedIdentity actor, PipelineDeploymentDTO deployment) {
		var plan = deployment.outputs().getFirst().plan();
		var inputs = deployment.outputs().stream().flatMap(o -> o.plan().inputs().stream()).distinct().toList();
		FlowDetailDTO result = this.flowCatalogService.publish(actor, plan.flowId(), deployment.version(), inputs);
		if (result.publishedVersion() != plan.release())
			throw new BusinessException(409, "FLOW_CHANGED", "管道部署版本已变化");
	}

	/**
	 * 校验结构或限量预览，不持久化样例行。
	 * @param actor 当前使用者
	 * @param nodes 待检查的规则图
	 * @param nodeId 节点或拆分端口，空值时检查全部输出
	 * @param execute 是否实际查询
	 * @return 目标的结构、样例或配置错误
	 */
	public FlowPreviewDTO preview(AuthenticatedIdentity actor, List<FlowNodeDTO> nodes, String nodeId,
			boolean execute) {
		Instant started = Instant.now();
		try {
			var graph = FlowBindings.resolve(nodes, nodeId);
			CompiledFlow flow;
			if (nodeId == null || nodeId.isBlank()) {
				FlowCompiler.validateGraph(graph);
				flow = null;
				for (var node : graph) {
					if (!"OUTPUT".equals(node.kind()))
						continue;
					var compiled = compiler(actor, execute).compileOutput(graph, node.id());
					if (flow == null)
						flow = compiled;
				}
			}
			else {
				flow = compiler(actor, execute).compile(graph, nodeId, execute);
			}
			if (!execute)
				return new FlowPreviewDTO(flow.fields(), flow.sql(), List.of(), false, started, List.of(), List.of(),
						List.of(), 0);
			return readPreviewRows(actor, flow, started).preview();
		}
		catch (BusinessException ex) {
			if (!"INVALID_FLOW".equals(ex.code()))
				throw ex;
			LOG.warn("管道规则校验失败 stage=compile nodes={} nodeId={} code={}", nodes.size(), nodeId, ex.code());
			return new FlowPreviewDTO(List.of(), "", List.of(), false, started, List.of(ex.getMessage()), List.of(),
					List.of(), 0);
		}
	}

	private FlowCompiler compiler(AuthenticatedIdentity actor, boolean live) {
		return new FlowCompiler(
				node -> this.dataConnectionService.resolve(actor, node.sourceId(), node.tableId(), live), this.models);
	}

	private FlowRead readPreviewRows(AuthenticatedIdentity actor, CompiledFlow flow, Instant started) {
		return queryFlowRows(actor, flow, flow.inference() == null ? 20 : 3, started);
	}

	private FlowRead queryFlowRows(AuthenticatedIdentity actor, CompiledFlow flow, int limit, Instant started) {
		LOG.debug("执行清洗查询 sources={} parameters={} limit={}", flow.sources().size(), flow.parameters().size(), limit);
		QueryResultDTO result = this.dataConnectionService.query(actor, flow.sources(), flow.readSql(),
				flow.parameters(), limit);
		LOG.trace("清洗结果 rows={} truncated={} gates={}", result.rows().size(), result.truncated(), flow.gates().size());
		return FlowRead.collect(flow, result, started);
	}

	/**
	 * 只访问目标输出分支的来源。
	 * @param actor 读取者
	 * @param snapshot 经访问校验的已部署版本
	 * @param outputId 需要重新编译的输出节点
	 * @return 与快照中的依赖匹配的查询
	 */
	private CompiledFlow compile(AuthenticatedIdentity actor, PublishedFlowDTO snapshot, String outputId) {
		var graph = FlowBindings.resolve(snapshot.flow().nodes());
		var compiled = compiler(actor, true).compileOutput(graph, outputId);
		// 版本快照固定整图的来源。只解析本次输出涉及的表，其他分支不产生额外访问。
		if (!snapshot.inputs().containsAll(compiled.dependencies()))
			throw new BusinessException(409, "INPUT_CHANGED", "来源或表结构已变更，请检查并重新部署管道");
		return compiled;
	}

	@Override
	public PipelineResultDTO execute(AuthenticatedIdentity actor, PipelinePlanDTO plan, PipelineQueryDTO query) {
		if (query.limit() < 1 || query.limit() > 500
				|| (query.field() != null && !query.field().isEmpty() && query.value() == null))
			throw new BusinessException(400, "INVALID_FLOW_INPUT", "读取范围或筛选参数无效");
		Execution execution = executePublishedFlow(actor, plan.flowId(), plan.release(), plan.outputId(), plan,
				(flow, started) -> {
					CompiledFlow selected = flow.select(query);
					return queryFlowRows(actor, selected, query.limit(), started);
				});
		return requireAcceptedResult(execution);
	}

	@Override
	public PipelineResultDTO executeBatches(AuthenticatedIdentity actor, PipelinePlanDTO plan, String field,
			String value, int batchSize, int maxRows, Consumer<List<List<String>>> consumer) {
		return batches(actor, plan, field, value, batchSize, maxRows, consumer, false);
	}

	@Override
	public PipelineResultDTO executeIncremental(AuthenticatedIdentity actor, PipelinePlanDTO plan, String field,
			String value, int batchSize, int maxRows, Consumer<List<List<String>>> consumer) {
		return batches(actor, plan, field, value, batchSize, maxRows, consumer, true);
	}

	private PipelineResultDTO batches(AuthenticatedIdentity actor, PipelinePlanDTO plan, String field, String value,
			int batchSize, int maxRows, Consumer<List<List<String>>> consumer, boolean incremental) {
		if (batchSize < 1 || batchSize > 500 || maxRows < 1 || maxRows > this.dataReadProperties.maxRows()
				|| consumer == null || (field != null && !field.isBlank() && value == null))
			throw new BusinessException(400, "INVALID_FLOW_INPUT", "分批读取范围或筛选参数无效");
		Execution execution = executePublishedFlow(actor, plan.flowId(), plan.release(), plan.outputId(), plan,
				(compiled, started) -> {
					CompiledFlow flow = incremental ? compiled.window(field, value) : compiled.filtered(field, value);
					FlowBatchReceiver batches = new FlowBatchReceiver(flow, started, consumer);
					LOG.debug("分批执行清洗查询 sources={} batchSize={} maxRows={}", flow.sources().size(), batchSize, maxRows);
					boolean truncated = this.dataConnectionService.queryBatches(actor, flow.sources(), flow.readSql(),
							flow.parameters(), batchSize, maxRows, batches);
					return batches.finish(truncated);
				});
		return requireAcceptedResult(execution);
	}

	private PipelineResultDTO requireAcceptedResult(Execution execution) {
		if (execution.read().rejected())
			throw new BusinessException(422, "QUALITY_REJECTED", "质量门禁未通过，请检查管道质量问题");
		FlowPreviewDTO result = execution.read().preview();
		return new PipelineResultDTO(result.rows(), result.truncated(), result.issues());
	}

	/**
	 * 重新取数不改变部署版本。
	 * @param actor 预览者
	 * @param id 管道标识
	 * @param release 已部署版本
	 * @param outputId 已部署的输出节点标识
	 * @return 本次查询的样例和质量结果
	 */
	public FlowPreviewDTO previewPublished(AuthenticatedIdentity actor, String id, long release, String outputId) {
		Execution execution = executePublishedFlow(actor, id, release, outputId, null,
				(flow, started) -> readPreviewRows(actor, flow, started));
		return execution.read().preview();
	}

	/**
	 * 读取前核对计划，失败后仅保存运行结果，不替换部署定义。
	 * @param actor 读取主体
	 * @param id 管道标识
	 * @param release 固定版本
	 * @param outputId 指定输出节点
	 * @param expected 数据集绑定计划，历史预览时为空
	 * @param execute 有界读取操作
	 * @return 运行标识及质量检查结果
	 */
	private Execution executePublishedFlow(AuthenticatedIdentity actor, String id, long release, String outputId,
			PipelinePlanDTO expected, BiFunction<CompiledFlow, Instant, FlowRead> execute) {
		PublishedFlowDTO snapshot = expected == null ? this.flowRepository.visibleDeployment(actor, id, release)
				: this.flowRepository.published(actor, id, release);
		String runId = UUID.randomUUID().toString();
		Instant started = Instant.now();
		FlowRead read;
		try {
			CompiledFlow flow = compile(actor, snapshot, outputId);
			if (expected != null
					&& !flow.plan(snapshot.flow().id(), release, snapshot.flow().name(), outputId).equals(expected))
				throw new BusinessException(409, "FLOW_CHANGED", "规则和数据集绑定的定义不一致");
			read = execute.apply(flow, started);
		}
		catch (RuntimeException ex) {
			String code = ex instanceof BusinessException business ? business.code() : ex.getClass().getSimpleName();
			String state = "QUERY_CANCELLED".equals(code) || Thread.currentThread().isInterrupted() ? "CANCELLED"
					: "FAILED";
			LOG.warn("固定规则执行未完成 flowId={} release={} runId={} code={}", id, release, runId, code, ex);
			try {
				this.flowCatalogService.recordRun(actor, runId, id, release, started, 0, state, List.of());
			}
			catch (RuntimeException recording) {
				ex.addSuppressed(recording);
				LOG.error("保存管道运行失败记录异常 runId={}", runId, recording);
			}
			throw ex;
		}
		FlowPreviewDTO result = read.preview();
		String outcome = read.rejected() ? "REJECTED" : result.truncated() ? "TRUNCATED" : "SUCCEEDED";
		this.flowCatalogService.recordRun(actor, runId, id, release, started, read.count(), outcome, read.faults());
		return new Execution(runId, read);
	}

	/**
	 * 一次固定版本执行的结果。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record Execution(String runId, FlowRead read) {
	}

}
