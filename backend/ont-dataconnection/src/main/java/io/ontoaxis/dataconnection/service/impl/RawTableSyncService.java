package io.ontoaxis.dataconnection.service.impl;

import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.RawTableDTO;
import io.ontoaxis.dataconnection.dto.RawTablePullDTO;
import io.ontoaxis.dataconnection.dto.SourceMetadataDTO;

import org.springframework.stereotype.Service;

/**
 * 在本地读写事务之间通过 Trino 拉取结构，失败时保留原登记。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class RawTableSyncService {

	private static final SafeLogger LOG = SafeLogger.getLogger(RawTableSyncService.class);

	private final RawTableService tables;

	private final DynamicCatalogService catalogs;

	public RawTableSyncService(RawTableService tables, DynamicCatalogService catalogs) {
		this.tables = tables;
		this.catalogs = catalogs;
	}

	/**
	 * 只接受来源路径和预期版本，字段由服务端重新读取，不信任浏览器的预览内容。
	 * @param actor 负责人
	 * @param sourceId 数据源标识
	 * @param request 拉取或同步的目标
	 * @return 已提交的登记摘要
	 */
	public RawTableDTO pull(AuthenticatedIdentity actor, String sourceId, RawTablePullDTO request) {
		long start = System.nanoTime();
		LOG.debug("准备拉取原始表结构 sourceId={} rawTableId={} sourceVersion={}", sourceId, request.id(),
				request.sourceVersion());
		try {
			this.tables.checkPull(actor, sourceId, request);
			List<SourceMetadataDTO> fields = this.catalogs.metadata(actor, sourceId, request.schemaName(),
					request.tableName());
			RawTableDTO saved = this.tables.save(actor, sourceId, request, fields);
			LOG.info("原始表结构已保存 sourceId={} rawTableId={} fields={} version={} elapsedMs={}", sourceId, saved.id(),
					saved.fieldCount(), saved.version(), (System.nanoTime() - start) / 1_000_000);
			return saved;
		}
		catch (BusinessException ex) {
			LOG.debug("原始表拉取未完成 sourceId={} rawTableId={} code={}", sourceId, request.id(), ex.code(), ex);
			throw ex;
		}
	}

}
