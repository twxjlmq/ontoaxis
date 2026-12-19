package io.ontoaxis.object.service.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.dto.DatasetQueryDTO;
import io.ontoaxis.dataset.dto.DatasetReadDTO;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectSyncRunDTO;
import io.ontoaxis.object.dto.ObjectSyncStartDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.repository.impl.JooqObjectSyncRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.service.ObjectSyncAuthorization;

import org.springframework.stereotype.Service;

/**
 * 通过数据集公开接口执行固定版本的全量或增量同步。每次预览或重试都重新读取，只有完整且通过质量校验的运行可以发布。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObjectSyncService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectSyncService.class);

	private final DatasetService datasetService;

	private final ObjectMappingService objectMappingService;

	private final ObjectSyncTransactionService objectSyncTransactionService;

	private final JooqObjectTypeRepository jooqObjectTypeRepository;

	private final JooqObjectSyncRepository jooqObjectSyncRepository;

	private final DataReadProperties dataReadProperties;

	private final ObjectSyncAuthorization objectSyncAuthorization;

	/**
	 * 读取在事务外执行，领取、分批暂存和发布各自经过事务代理。
	 * @param datasetService 有界读取接口
	 * @param objectMappingService 映射校验与列序解析
	 * @param objectSyncTransactionService 同步短事务服务
	 * @param jooqObjectTypeRepository 类型及发布版本仓储
	 * @param jooqObjectSyncRepository 运行与暂存仓储
	 * @param objectSyncAuthorization 提交前授权校验
	 * @param dataReadProperties 读取行数和交付批量
	 */
	public ObjectSyncService(DatasetService datasetService, ObjectMappingService objectMappingService,
			ObjectSyncTransactionService objectSyncTransactionService,
			JooqObjectTypeRepository jooqObjectTypeRepository, JooqObjectSyncRepository jooqObjectSyncRepository,
			ObjectSyncAuthorization objectSyncAuthorization, DataReadProperties dataReadProperties) {
		this.dataReadProperties = dataReadProperties;
		this.datasetService = datasetService;
		this.objectMappingService = objectMappingService;
		this.objectSyncTransactionService = objectSyncTransactionService;
		this.jooqObjectTypeRepository = jooqObjectTypeRepository;
		this.jooqObjectSyncRepository = jooqObjectSyncRepository;
		this.objectSyncAuthorization = objectSyncAuthorization;
	}

	/**
	 * 通过类型归属限制所有运行查询。
	 * @param actor 已授权的类型负责人
	 * @param typeId 对象类型标识
	 * @param page 从一开始的页码
	 * @param size 单页记录数
	 * @return 按启动时间倒序的运行记录
	 */
	public AccessPage<ObjectSyncRunDTO> list(AuthenticatedIdentity actor, String typeId, int page, int size) {
		String authorizedTypeId = this.jooqObjectTypeRepository.loadTypeSummary(actor, typeId).id();
		return this.jooqObjectSyncRepository.list(authorizedTypeId, page, size);
	}

	/**
	 * @param actor 入口已授权的类型负责人
	 * @param typeId 对象类型标识
	 * @param release 当前已发布版本
	 * @param runId 幂等请求号，重复提交不重新读取
	 * @param preview 仅比较差异
	 * @param retryOf 原失败或取消运行号，初次为空串
	 * @return 当前运行结果，包含失败时的安全提示
	 */
	public ObjectSyncRunDTO syncObjects(AuthenticatedIdentity actor, String typeId, long release, String runId,
			boolean preview, String retryOf) {
		return syncObjects(actor, typeId, release, runId, preview, retryOf, "");
	}

	/**
	 * @param actor 已授权的类型负责人
	 * @param typeId 对象类型标识
	 * @param release 当前已发布版本
	 * @param runId 幂等请求号
	 * @param preview 仅比较差异
	 * @param retryOf 原失败或取消运行号
	 * @param cursorField 数据集中的单调递增整数列，未指定时全量读取
	 * @return 本轮执行结果或重放的原结果
	 */
	public ObjectSyncRunDTO syncObjects(AuthenticatedIdentity actor, String typeId, long release, String runId,
			boolean preview, String retryOf, String cursorField) {
		ObjectSyncStartDTO start = this.objectSyncTransactionService.begin(actor, UuidIdentifier.normalize(typeId),
				release, UuidIdentifier.normalize(runId), preview,
				retryOf.isEmpty() ? "" : UuidIdentifier.normalize(retryOf), cursorField == null ? "" : cursorField);
		ObjectSyncRunDTO run = start.run();
		if (start.definition() == null) {
			LOG.debug("重复请求返回原同步状态 runId={} status={}", run.id(), run.status());
			return run;
		}
		LOG.info("开始对象同步 runId={} typeId={} release={} readId={} preview={}", run.id(), typeId, release, run.readId(),
				preview);
		try {
			ObjectSyncRunDTO result = readObjectBatches(actor, start);
			LOG.info("对象同步结束 runId={} status={} created={} updated={} unchanged={} missing={}", result.id(),
					result.status(), result.created(), result.updated(), result.unchanged(), result.missing());
			return result;
		}
		catch (BusinessException failure) {
			LOG.warn("对象同步未完成 runId={} code={}", run.id(), failure.code(), failure);
			ObjectSyncRunDTO result = this.objectSyncTransactionService.stop(actor, run.typeId(), run.id(), false,
					List.of(failure.getMessage()));
			if (failure.status() == 401 || failure.status() == 403)
				throw failure;
			return result;
		}
		catch (RuntimeException failure) {
			LOG.error("对象同步执行异常 runId={}", run.id(), failure);
			return this.objectSyncTransactionService.stop(actor, run.typeId(), run.id(), false,
					List.of("同步异常，请根据运行标识查看服务日志"));
		}
	}

	/**
	 * 读取完整且无质量问题后才进入发布阶段。
	 * @param actor 已授权的类型负责人
	 * @param start 带有固定定义的领取结果
	 * @return 运行结果，包括未通过完整性校验时的提示
	 */
	private ObjectSyncRunDTO readObjectBatches(AuthenticatedIdentity actor, ObjectSyncStartDTO start) {
		ObjectSyncRunDTO run = start.run();
		List<DatasetColumnDTO> columns = this.datasetService.columns(actor, run.datasetId(), run.revision());
		List<Integer> positions = this.objectMappingService.positions(start.definition(), columns);
		var cursor = new SyncCursor(columns, run.cursorField(), start.lowerBound());
		int limit = this.dataReadProperties.maxRows();
		var query = DatasetQueryDTO.sync(run.revision(), run.cursorField(), start.lowerBound(), limit, run.readId(),
				run.preview());
		LOG.debug("对象同步读取范围 runId={} incremental={} resumed={}", run.id(), !run.cursorField().isEmpty(),
				!start.lowerBound().isEmpty());
		StagingBatch batch = new StagingBatch(actor, run, start.definition(), positions, columns.size());
		DatasetReadDTO result = this.datasetService.readBatches(actor, run.datasetId(), query,
				this.dataReadProperties.batchSize(), rows -> {
					cursor.accept(rows);
					batch.accept(rows);
				});
		if (!result.complete() || !result.issues().isEmpty() || !run.readId().equals(result.id())) {
			List<String> issues = result.issues().isEmpty() ? List.of("结果不完整或超过 " + query.limit() + " 行上限，已有实例保持不变")
					: result.issues().stream().limit(20).toList();
			LOG.warn("对象同步读取未通过完整性和质量校验 runId={} rows={} issues={}", run.id(), result.rowCount(), issues.size());
			return this.objectSyncTransactionService.stop(actor, run.typeId(), run.id(), false, issues);
		}
		// 执行授权可能读取外部目录。紧邻提交复核，避免持有数据库行锁等待目录响应。
		this.objectSyncAuthorization.requireExecution(actor);
		return this.objectSyncTransactionService.commit(actor, run, start.definition(), result.rowCount(),
				cursor.value());
	}

	/**
	 * 先关闭提交入口，再尽力中断本机读取。跨节点取消由下一批暂存或提交检查生效。
	 * @param actor 已授权的类型负责人
	 * @param typeId 对象类型标识
	 * @param runId 同步运行标识
	 * @return 取消结果或原有终态
	 */
	public ObjectSyncRunDTO cancel(AuthenticatedIdentity actor, String typeId, String runId) {
		ObjectSyncRunDTO result = this.objectSyncTransactionService.stop(actor, typeId, runId, true, List.of());
		if ("CANCELLED".equals(result.status())) {
			try {
				boolean stopped = this.datasetService.cancel(actor, result.datasetId(), result.readId());
				LOG.info("已取消对象同步 runId={} interrupted={}", result.id(), stopped);
			}
			catch (RuntimeException failure) {
				LOG.warn("同步已取消，中断上游读取失败 runId={}", result.id(), failure);
			}
		}
		return result;
	}

	/**
	 * 单次有界读取的顺序回调。仅持有当前批，跨批重复检查由暂存表执行。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private final class StagingBatch implements Consumer<List<List<String>>> {

		private final AuthenticatedIdentity actor;

		private final ObjectSyncRunDTO run;

		private final ObjectTypeDefinitionDTO definition;

		private final List<Integer> positions;

		private final int width;

		private int offset;

		/**
		 * 一个读取请求对应一个回调，记录累计行数。
		 * @param actor 已授权的类型负责人
		 * @param run 已领取的运行
		 * @param definition 固定版本的映射定义
		 * @param positions 各属性对应的来源位置，非来源属性为负数
		 * @param width 数据集发布列数
		 */
		private StagingBatch(AuthenticatedIdentity actor, ObjectSyncRunDTO run, ObjectTypeDefinitionDTO definition,
				List<Integer> positions, int width) {
			this.actor = actor;
			this.run = run;
			this.definition = definition;
			this.positions = positions;
			this.width = width;
		}

		@Override
		public void accept(List<List<String>> rows) {
			List<Map<String, String>> batch = new ArrayList<>(rows.size());
			String key = this.definition.identity().getFirst();
			for (List<String> row : rows) {
				try {
					if (row.size() != this.width)
						throw new BusinessException(422, "SYNC_COLUMNS", "数据集实际列数与发布定义不符");
					Map<String, String> values = new LinkedHashMap<>();
					for (int i = 0; i < this.positions.size(); i++) {
						ObjectPropertyDTO property = this.definition.properties().get(i);
						values.put(property.code(),
								ObjectMappingService.mappedValue(property, row, this.positions.get(i)));
					}
					String value = values.get(key);
					if (value == null || value.isBlank() || value.length() > 512)
						throw new BusinessException(422, "SYNC_INVALID_KEY", "主键不能为空或超出 512 字符");
					batch.add(values);
				}
				catch (BusinessException failure) {
					throw new BusinessException(422, "SYNC_MAPPING",
							"第 " + (this.offset + batch.size() + 1) + " 行 · " + failure.getMessage(), failure);
				}
			}
			ObjectSyncService.this.objectSyncTransactionService.stage(this.actor, this.run, key, batch, this.offset);
			this.offset += rows.size();
			LOG.trace("对象批次已暂存 runId={} rowCount={}", this.run.id(), this.offset);
		}

	}

}
