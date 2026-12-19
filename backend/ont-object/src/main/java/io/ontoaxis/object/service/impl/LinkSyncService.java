package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataset.dto.DatasetQueryDTO;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.LinkInstanceDTO;
import io.ontoaxis.object.dto.LinkMappingDTO;
import io.ontoaxis.object.dto.LinkStageDTO;
import io.ontoaxis.object.dto.LinkSyncRunDTO;
import io.ontoaxis.object.dto.LinkSyncStartDTO;
import io.ontoaxis.object.repository.impl.JooqLinkInstanceRepository;
import io.ontoaxis.object.repository.impl.JooqLinkSyncRepository;
import io.ontoaxis.object.repository.impl.JooqLinkTypeRepository;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.ObjectSyncAuthorization;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 按固定关联定义匹配端点，关系数据集只按需分批读取，外键直接从已提交实例读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class LinkSyncService implements LinkInstanceReader {

	private static final SafeLogger LOG = SafeLogger.getLogger(LinkSyncService.class);

	private final LinkSyncTransactionService linkSyncTransactionService;

	private final LinkMappingService linkMappingService;

	private final DatasetService datasetService;

	private final ObjectSyncAuthorization objectSyncAuthorization;

	private final DataReadProperties dataReadProperties;

	private final JooqLinkTypeRepository jooqLinkTypeRepository;

	private final JooqLinkSyncRepository jooqLinkSyncRepository;

	private final JooqLinkInstanceRepository jooqLinkInstanceRepository;

	private final ObjectSecurityService security;

	/**
	 * 使用独立事务服务隔离远程取数、分批暂存与原子发布。
	 * @param linkSyncTransactionService 具有独立事务边界的执行服务
	 * @param linkMappingService 端点和列映射解析器
	 * @param datasetService 数据集读取和版本保留契约
	 * @param objectSyncAuthorization 提交前检查当前授权
	 * @param dataReadProperties 服务端读取限额
	 * @param jooqLinkTypeRepository 类型目录及引用锁
	 * @param jooqLinkSyncRepository 运行和暂存仓储
	 * @param security 对象端点授权
	 * @param jooqLinkInstanceRepository 双向查询与解除仓储
	 */
	public LinkSyncService(LinkSyncTransactionService linkSyncTransactionService, LinkMappingService linkMappingService,
			DatasetService datasetService, ObjectSyncAuthorization objectSyncAuthorization,
			DataReadProperties dataReadProperties, JooqLinkTypeRepository jooqLinkTypeRepository,
			JooqLinkSyncRepository jooqLinkSyncRepository, JooqLinkInstanceRepository jooqLinkInstanceRepository,
			ObjectSecurityService security) {
		this.security = security;
		this.linkSyncTransactionService = linkSyncTransactionService;
		this.linkMappingService = linkMappingService;
		this.datasetService = datasetService;
		this.objectSyncAuthorization = objectSyncAuthorization;
		this.dataReadProperties = dataReadProperties;
		this.jooqLinkTypeRepository = jooqLinkTypeRepository;
		this.jooqLinkSyncRepository = jooqLinkSyncRepository;
		this.jooqLinkInstanceRepository = jooqLinkInstanceRepository;
	}

	/**
	 * 通过独立运行号试算或提交当前版本的关系。
	 * @param actor 可信入口解析的负责人
	 * @param typeId 关联类型标识
	 * @param version 期望版本，创建时为零
	 * @param runId 幂等运行号
	 * @param preview 仅试算差异，不写入事实
	 * @param cursorField 递增的整数列，空串时进行全量同步
	 * @return 本次或重放的运行报告
	 */
	public LinkSyncRunDTO sync(AuthenticatedIdentity actor, String typeId, long version, String runId, boolean preview,
			String cursorField) {
		return sync(actor, typeId, version, runId, preview, "", cursorField);
	}

	/**
	 * 重试需要新的幂等号，仍以本类型已提交的进度作为起点。
	 * @param actor 当前操作人
	 * @param typeId 关联类型
	 * @param version 期望的关联版本
	 * @param runId 本次运行号
	 * @param preview 是否仅预览
	 * @param retryOf 原失败运行号，首次为空串
	 * @param cursorField 增量列，空串表示全量
	 * @return 同步或重放结果
	 */
	public LinkSyncRunDTO sync(AuthenticatedIdentity actor, String typeId, long version, String runId, boolean preview,
			String retryOf, String cursorField) {
		var start = linkSyncTransactionService.begin(actor, UuidIdentifier.normalize(typeId), version,
				UuidIdentifier.normalize(runId), preview, retryOf.isEmpty() ? "" : UuidIdentifier.normalize(retryOf),
				cursorField);
		if (start.definition() == null)
			return start.run();
		LOG.info("开始关联同步 typeId={} runId={} preview={} incremental={}", typeId, runId, preview, !cursorField.isEmpty());
		try {
			int count = 0;
			String candidate = "";
			if ("DATASET".equals(start.definition().mode())) {
				var mapping = linkMappingService.resolve(actor, start.definition());
				var cursor = new SyncCursor(mapping.columns(), cursorField, start.lowerBound());
				count = readLinkBatches(actor, start, mapping, cursor);
				candidate = cursor.value();
			}
			objectSyncAuthorization.requireLinkExecution(actor);
			var result = linkSyncTransactionService.commit(actor, start, count, candidate);
			LOG.info("关联同步结束 runId={} status={} matched={} created={} ended={}", runId, result.status(),
					result.matched(), result.created(), result.ended());
			return result;
		}
		catch (BusinessException ex) {
			LOG.warn("关联同步失败 runId={} code={}", runId, ex.code(), ex);
			var failed = linkSyncTransactionService.fail(actor, start.run(), ex.getMessage());
			if (ex.status() == 401 || ex.status() == 403)
				throw ex;
			return failed;
		}
		catch (RuntimeException ex) {
			LOG.error("关联同步异常 runId={}", runId, ex);
			return linkSyncTransactionService.fail(actor, start.run(), "关联同步异常，请按运行标识检查服务日志");
		}
	}

	/**
	 * 先校验当前用户归属再查看运行。
	 * @param actor 可信入口解析的负责人
	 * @param typeId 关联类型标识
	 * @param page 从一开始的页码
	 * @param size 每页条数
	 * @return 同类型的同步历史页
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<LinkSyncRunDTO> runs(AuthenticatedIdentity actor, String typeId, int page, int size) {
		PageRequest.validateSearch("", page, size);
		return jooqLinkSyncRepository.list(jooqLinkTypeRepository.loadLinkType(actor, typeId, false).id(), page, size);
	}

	/**
	 * 当前与历史视图均要求至少指定一个查询范围。
	 * @param actor 可信入口解析的负责人
	 * @param typeId 关联类型标识或空串
	 * @param outgoingOnly 是否仅查询作为来源端的记录
	 * @param objectId 任一端实例标识，空串表示不限
	 * @param history 是否只返回已关闭区间
	 * @param page 从一开始的页码
	 * @param size 每页条数
	 * @return 当前或历史的关系页
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	@Override
	public AccessPage<LinkInstanceDTO> instances(AuthenticatedIdentity actor, String typeId, String objectId,
			boolean outgoingOnly, boolean history, int page, int size) {
		PageRequest.validateSearch("", page, size);
		if ((outgoingOnly || typeId.isBlank()) && objectId.isBlank())
			throw new BusinessException(422, "LINK_SCOPE", "请选择关联类型或对象");
		return jooqLinkInstanceRepository.list(actor, typeId, objectId, outgoingOnly, history, page, size,
				security.authorized(actor));
	}

	/**
	 * 关闭业务区间，保留历史关系。
	 * @param actor 可信入口解析的负责人
	 * @param id 待解除的关联实例
	 * @param version 期望版本，创建时为零
	 */
	@Transactional
	public void unlink(AuthenticatedIdentity actor, String id, long version) {
		jooqLinkInstanceRepository.unlink(actor, id, version);
		LOG.info("解除关联 instanceId={} version={}", id, version);
	}

	/**
	 * 通过数据集公开契约分批交付，完整性不满足时拒绝发布。
	 * @param actor 可信入口解析的负责人
	 * @param start 已领取的运行及固定定义
	 * @param mapping 本次匹配的列序及业务键
	 * @param cursor 跨批校验本次读取范围
	 * @return 完整交付的行数
	 */
	private int readLinkBatches(AuthenticatedIdentity actor, LinkSyncStartDTO start, LinkMappingDTO mapping,
			SyncCursor cursor) {
		var definition = start.definition();
		String field = start.run().cursorField();
		var query = DatasetQueryDTO.sync(definition.revision(), field, start.lowerBound(), dataReadProperties.maxRows(),
				start.readId(), start.run().preview());
		var receiver = new LinkBatch(actor, start, mapping, cursor);
		var result = datasetService.readBatches(actor, definition.datasetId(), query, dataReadProperties.batchSize(),
				receiver);
		if (!result.complete() || !result.issues().isEmpty() || !start.readId().equals(result.id())
				|| receiver.offset != result.rowCount())
			throw new BusinessException(422, "LINK_INCOMPLETE", "关系数据集读取不完整或质量校验失败，已有关系保持不变");
		return result.rowCount();
	}

	/**
	 * 仅持有当前批次，保留来源行号以便对应质量诊断。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private final class LinkBatch implements Consumer<List<List<String>>> {

		private final AuthenticatedIdentity actor;

		private final LinkSyncStartDTO start;

		private final LinkMappingDTO mapping;

		private final List<String> columns;

		private final SyncCursor cursor;

		private int offset;

		/**
		 * 为单次分批读取独立维护行号。
		 * @param actor 可信入口解析的负责人
		 * @param start 已领取的运行及固定定义
		 * @param mapping 本次匹配的列序及业务键
		 * @param cursor 候选同步进度
		 */
		private LinkBatch(AuthenticatedIdentity actor, LinkSyncStartDTO start, LinkMappingDTO mapping,
				SyncCursor cursor) {
			this.actor = actor;
			this.start = start;
			this.mapping = mapping;
			this.columns = mapping.columns().stream().map(DatasetColumnDTO::name).toList();
			this.cursor = cursor;
		}

		@Override
		public void accept(List<List<String>> rows) {
			var definition = start.definition();
			this.cursor.accept(rows);
			var batch = new ArrayList<LinkStageDTO>();
			for (var row : rows) {
				if (row.size() != columns.size())
					throw new BusinessException(409, "LINK_COLUMNS_CHANGED", "关联列结构已变更");
				var values = new LinkedHashMap<String, String>();
				definition.attributes().forEach((key, field) -> {
					var value = row.get(columns.indexOf(field));
					if (value != null)
						values.put(key, value);
				});
				try {
					batch.add(new LinkStageDTO(
							PropertyValues.normalize(mapping.sourceKey(),
									row.get(columns.indexOf(definition.sourceField()))),
							PropertyValues.normalize(mapping.targetKey(),
									row.get(columns.indexOf(definition.targetField()))),
							values));
				}
				catch (BusinessException ex) {
					throw new BusinessException(422, "LINK_KEY_INVALID",
							"第 " + (offset + batch.size() + 1) + " 行的端点键不合法", ex);
				}
			}
			linkSyncTransactionService.stage(actor, start.run(), batch, offset);
			offset += rows.size();
			LOG.trace("暂存关联数据集行 runId={} rows={}", start.run().id(), offset);
		}

	}

}
