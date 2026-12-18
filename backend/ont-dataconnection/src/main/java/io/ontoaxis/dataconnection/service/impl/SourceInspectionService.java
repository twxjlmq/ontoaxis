package io.ontoaxis.dataconnection.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.DataSourceDTO;
import org.springframework.stereotype.Service;

/**
 * 对当前保存的连接执行手动检查，网络请求不占用数据库事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class SourceInspectionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(SourceInspectionService.class);

	private final DataSourceService sources;

	private final SourceActivityService history;

	private final DynamicCatalogService catalogs;

	private final ResourceConnectionService resources;

	private final ApiEndpointFetchService endpoints;

	public SourceInspectionService(DataSourceService sources, SourceActivityService history,
			DynamicCatalogService catalogs, ResourceConnectionService resources, ApiEndpointFetchService endpoints) {
		this.endpoints = endpoints;
		this.sources = sources;
		this.history = history;
		this.catalogs = catalogs;
		this.resources = resources;
	}

	/** 记录已保存来源的检查结果，拒绝将草稿测试混入正式记录。 */
	public int check(AuthenticatedIdentity actor, String id, boolean database) {
		DataSourceDTO source = sources.detail(actor, id);
		if (!source.enabled())
			throw new BusinessException(409, "SOURCE_DISABLED", "数据源已停用");
		if (database == source.catalog().isEmpty())
			throw new BusinessException(400, "INVALID_SOURCE_TYPE", "数据源类型不匹配");
		long start = System.nanoTime();
		int count = 0;
		try {
			if (database)
				count = catalogs.metadata(actor, id, "", "").size();
			else if (!"rest-api".equals(source.connector()) || !endpoints.checkFirstGet(actor, id, source.version()))
				resources.testSaved(actor, id);
			if (sources.detail(actor, id).version() != source.version())
				throw new BusinessException(409, "SOURCE_CHANGED", "数据源已变化");
		}
		catch (BusinessException ex) {
			record(actor, source, "检查失败 · " + ex.code(), false, start);
			throw ex;
		}
		record(actor, source, database ? "可访问 " + count + " 个库或模式" : "来源验证通过", true, start);
		return count;
	}

	private void record(AuthenticatedIdentity actor, DataSourceDTO source, String message, boolean success,
			long start) {
		try {
			history.health(actor, source, message, success, (System.nanoTime() - start) / 1_000_000);
		}
		catch (RuntimeException ex) {
			LOG.error("连接检查历史写入失败 sourceId={}", source.id(), ex);
		}
	}

}
