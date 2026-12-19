package io.ontoaxis.dataset.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.dto.DatasetDefinitionDTO;
import io.ontoaxis.dataset.dto.DatasetPreviewDTO;
import io.ontoaxis.dataset.dto.DatasetQueryDTO;
import io.ontoaxis.dataset.dto.DatasetReadDTO;
import io.ontoaxis.dataset.repository.DatasetRepository;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.pipeline.dto.PipelineQueryDTO;
import io.ontoaxis.pipeline.dto.PipelineResultDTO;
import io.ontoaxis.pipeline.service.PipelineService;
import org.springframework.stereotype.Service;

/**
 * 查询、统计和导出走同一有界执行路径。远程查询只在专用虚拟线程中执行，主动取消会中断 Trino 轮询。 每次读取单独记录阶段和质量摘要，不把行值、筛选值或来源凭据写入元数据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultDatasetService implements DatasetService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultDatasetService.class);

	private final DatasetRepository repository;

	private final PipelineService pipelines;

	private final ConcurrentHashMap<String, FutureTask<PipelineResultDTO>> running = new ConcurrentHashMap<>();

	private final DataReadProperties dataReadProperties;

	private final DatasetQualityService datasetQualityService;

	public DefaultDatasetService(DatasetRepository repository, PipelineService pipelines,
			DataReadProperties dataReadProperties, DatasetQualityService datasetQualityService) {
		this.datasetQualityService = datasetQualityService;
		this.dataReadProperties = dataReadProperties;
		this.repository = repository;
		this.pipelines = pipelines;
	}

	@Override
	public List<DatasetColumnDTO> columns(AuthenticatedIdentity actor, String id, long revision) {
		this.repository.get(actor, id);
		var def = this.repository.definition(id, revision);
		List<DatasetColumnDTO> columns = new ArrayList<>();
		for (int index = 0; index < def.fields().size(); index++) {
			var field = def.fields().get(index);
			columns.add(new DatasetColumnDTO(field.name(), def.plan().fields().get(index).type(), field.unit()));
		}
		return List.copyOf(columns);
	}

	@Override
	public void retain(AuthenticatedIdentity actor, String id, long revision, String typeId, String typeCode,
			long release) {
		this.repository.lockActive(actor, id);
		this.repository.replaceMapping(actor, id, revision, typeId, typeCode, release);
		LOG.debug("登记类型映射 datasetId={} revision={} typeId={} release={}", id, revision, typeId, release);
	}

	@Override
	public void release(AuthenticatedIdentity actor, String typeId) {
		this.repository.deleteMapping(actor, typeId);
		LOG.debug("释放类型映射 typeId={}", typeId);
	}

	@Override
	public DatasetPreviewDTO read(AuthenticatedIdentity actor, String id, DatasetQueryDTO query) {
		return executeDatasetQuery(actor, id, query, false, null, 0).preview();
	}

	/** 独立授权的限量导出，不创建长期缓存或下载链接。 */
	public DatasetPreviewDTO export(AuthenticatedIdentity actor, String id, DatasetQueryDTO query) {
		return executeDatasetQuery(actor, id, query, true, null, 0).preview();
	}

	@Override
	public DatasetReadDTO readBatches(AuthenticatedIdentity actor, String id, DatasetQueryDTO query, int batchSize,
			Consumer<List<List<String>>> receiver) {
		if (batchSize < 1 || batchSize > 500 || receiver == null)
			throw new BusinessException(422, "INVALID_BATCH", "请指定批次大小和消费方");
		var execution = executeDatasetQuery(actor, id, query, false, receiver, batchSize);
		var result = execution.preview();
		return new DatasetReadDTO(result.id(), execution.count(), !result.truncated() && result.issues().isEmpty(),
				result.issues());
	}

	@Override
	public boolean cancel(AuthenticatedIdentity actor, String id, String requestId) {
		var summary = this.repository.get(actor, id);
		var task = this.running.get(summary.id() + ":" + UuidIdentifier.normalize(requestId));
		return task != null && task.cancel(true);
	}

	/** 分批交付时响应中没有样例行，单独返回已交付的数量。 */
	private record Execution(DatasetPreviewDTO preview, int count) {
	}

	private boolean validSort(DatasetDefinitionDTO def, DatasetQueryDTO query) {
		if (query.sortField().isEmpty())
			return query.sortDirection().isEmpty();
		return ("ASC".equals(query.sortDirection()) || "DESC".equals(query.sortDirection()))
				&& def.fields().stream().anyMatch(f -> f.name().equals(query.sortField()));
	}

	private Execution executeDatasetQuery(AuthenticatedIdentity actor, String id, DatasetQueryDTO query, boolean export,
			Consumer<List<List<String>>> receiver, int batchSize) {
		var summary = this.repository.get(actor, id);
		var def = this.repository.definition(id, query.revision());
		var batches = receiver == null ? null
				: new BatchQuality(def.fields(), this.dataReadProperties.maxUniqueValues(), receiver);
		String field = query.field();
		String value = query.value();
		if (query.limit() < 1 || query.limit() > (batches == null ? 500 : this.dataReadProperties.maxRows())
				|| field == null || value == null || (query.incremental() && (batches == null || field.isBlank()))
				|| value.length() > 256 || (field.isEmpty() && query.exclude()) || !validSort(def, query)
				|| (batches != null && (query.exclude() || !query.sortField().isEmpty()))
				|| (field.isEmpty() ? !value.isEmpty() : def.fields().stream().noneMatch(f -> f.name().equals(field))))
			throw new BusinessException(422, "INVALID_SCOPE", "请检查筛选字段和读取范围");
		String run = UuidIdentifier.normalize(query.requestId());
		String key = summary.id() + ":" + run;
		String scope = query.incremental() ? "增量读取 " + field
				: field.isEmpty() ? "全部" : (query.exclude() ? "排除 " : "等值筛选 ") + field;
		if (!query.sortField().isEmpty())
			scope += " · 排序 " + query.sortField() + " " + query.sortDirection();
		scope += " · 最多 " + query.limit() + " 行";
		Instant started = Instant.now();
		boolean formalBatch = batches != null && !query.preview();
		String purpose = formalBatch ? "BATCH" : export ? "EXPORT" : "PREVIEW";
		var check = !formalBatch ? null
				: this.datasetQualityService.snapshot(actor, id, query.revision(), run, started, field.isEmpty());
		this.repository.start(actor, id, query.revision(), run, purpose, scope, BatchQuality.digest(value),
				query.retryOf());
		var task = new FutureTask<>(() -> batches == null
				? this.pipelines.execute(actor, def.plan(),
						new PipelineQueryDTO(field, value, query.exclude(), query.sortField(), query.sortDirection(),
								query.limit()))
				: query.incremental()
						? this.pipelines.executeIncremental(actor, def.plan(), field, value, batchSize, query.limit(),
								batches)
						: this.pipelines.executeBatches(actor, def.plan(), field, value, batchSize, query.limit(),
								batches));
		this.running.put(key, task);
		try {
			LOG.debug("开始数据集读取 datasetId={} revision={} runId={} limit={}", id, query.revision(), run, query.limit());
			Thread.startVirtualThread(task);
			var result = await(task, batches == null ? 90 : this.dataReadProperties.timeoutSeconds());
			this.repository.get(actor, id);
			var preview = batches == null ? statistics(run, started, def, result) : new DatasetPreviewDTO(run, started,
					List.of(), result.truncated(), List.of(), List.of(), result.issues());
			int count = batches == null ? preview.rows().size() : batches.count();
			if (export && (preview.truncated() || !preview.issues().isEmpty()))
				throw new BusinessException(422, "INCOMPLETE_EXPORT", "结果超出上限或存在质量问题，请缩小范围并核对数据");
			if (check != null)
				this.datasetQualityService.complete(actor, check, count, preview.truncated(), preview.issues().size(),
						"");
			else
				this.repository.finish(run, "SUCCEEDED", count, preview.truncated(),
						"质量提示 " + preview.issues().size() + " 项");
			LOG.info("数据集读取结束 datasetId={} runId={} count={} truncated={}", id, run, count, preview.truncated());
			return new Execution(preview, count);
		}
		catch (RuntimeException failure) {
			String code = failure instanceof BusinessException error ? error.code() : "EXECUTION_FAILED";
			try {
				if (check != null && !"QUERY_CANCELLED".equals(code))
					this.datasetQualityService.complete(actor, check, batches.count(), false, 0, code);
				else
					this.repository.finish(run, code.equals("QUERY_CANCELLED") ? "CANCELLED" : "FAILED", 0, false,
							code);
			}
			catch (RuntimeException reportFailure) {
				failure.addSuppressed(reportFailure);
				LOG.error("保存数据集读取结果失败 datasetId={} runId={}", id, run, reportFailure);
			}
			LOG.warn("数据集读取未完成 datasetId={} runId={} code={}", id, run, code, failure);
			throw failure;
		}
		finally {
			this.running.remove(key, task);
		}
	}

	private PipelineResultDTO await(FutureTask<PipelineResultDTO> task, int timeoutSeconds) {
		try {
			return task.get(timeoutSeconds, TimeUnit.SECONDS);
		}
		catch (ExecutionException failure) {
			if (failure.getCause() instanceof RuntimeException ex)
				throw ex;
			throw new IllegalStateException(failure);
		}
		catch (TimeoutException timeout) {
			task.cancel(true);
			throw new BusinessException(504, "QUERY_TIMEOUT", "数据集读取超时");
		}
		catch (InterruptedException | CancellationException cancelled) {
			task.cancel(true);
			if (cancelled instanceof InterruptedException)
				Thread.currentThread().interrupt();
			throw new BusinessException(409, "QUERY_CANCELLED", "本次数据集读取已取消");
		}
	}

	/** 对同一次有界样例计算质量指标，不宣称全量唯一。 */
	private DatasetPreviewDTO statistics(String run, Instant started, DatasetDefinitionDTO def,
			PipelineResultDTO result) {
		var issues = new ArrayList<>(result.issues());
		var nullCounts = new ArrayList<Integer>();
		var distinctCounts = new ArrayList<Integer>();
		for (int i = 0; i < def.fields().size(); i++) {
			var field = def.fields().get(i);
			int missing = 0;
			var distinct = new HashSet<String>();
			for (var row : result.rows()) {
				if (row.size() != def.fields().size())
					throw new BusinessException(409, "OUTPUT_CHANGED", "输出结构与定义不符");
				String value = row.get(i);
				if (value == null)
					missing++;
				else
					distinct.add(value);
			}
			nullCounts.add(missing);
			distinctCounts.add(distinct.size());
			if (field.required() && missing > 0)
				issues.add(field.name() + " 缺失 " + missing + " 行");
			if (field.unique() && distinct.size() + missing < result.rows().size())
				issues.add(field.name() + " 出现重复值");
		}
		return new DatasetPreviewDTO(run, started, result.rows(), result.truncated(), nullCounts, distinctCounts,
				issues);
	}

}
