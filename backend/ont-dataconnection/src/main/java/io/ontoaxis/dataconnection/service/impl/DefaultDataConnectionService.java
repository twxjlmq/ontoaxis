package io.ontoaxis.dataconnection.service.impl;

import java.util.List;
import java.util.function.Consumer;
import java.util.LinkedHashMap;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.RawInputDTO;
import io.ontoaxis.dataconnection.dto.QueryResultDTO;
import io.ontoaxis.dataconnection.service.DataConnectionService;
import io.ontoaxis.dataconnection.integration.SourceCredentials;
import io.ontoaxis.dataconnection.integration.TrinoMetadataClient;
import org.jooq.impl.DSL;
import org.jooq.SQLDialect;
import org.springframework.stereotype.Service;

/**
 * 根据负责人和稳定登记标识重新解析物理路径。远程调用前后校验依赖，凭据只进入本次 Trino 请求。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultDataConnectionService implements DataConnectionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultDataConnectionService.class);

	private final RawTableService tables;

	private final DataSourceService sources;

	private final DynamicCatalogService catalogs;

	private final SourceCredentials credentials;

	private final TrinoMetadataClient client;

	/** 复用接入层已有的授权范围、元数据校验和请求资源限制。 */
	public DefaultDataConnectionService(RawTableService tables, DataSourceService sources,
			DynamicCatalogService catalogs, SourceCredentials credentials, TrinoMetadataClient client) {
		this.tables = tables;
		this.sources = sources;
		this.catalogs = catalogs;
		this.credentials = credentials;
		this.client = client;
	}

	@Override
	public void retain(AuthenticatedIdentity actor, String sourceId, String tableId, long sourceVersion,
			String fingerprint, String flowId, long release) {
		this.tables.retain(actor, sourceId, tableId, sourceVersion, fingerprint, flowId, release);
	}

	@Override
	public RawInputDTO resolve(AuthenticatedIdentity actor, String sourceId, String tableId, boolean live) {
		var source = this.sources.detail(actor, sourceId);
		var table = this.tables.registered(actor, sourceId, tableId);
		var row = table.summary();
		if (live) {
			var fields = this.catalogs.metadata(actor, sourceId, row.schemaName(), row.tableName());
			if (!fields.equals(table.columns()) || source.version() != this.sources.detail(actor, sourceId).version()) {
				LOG.warn("清洗输入已变化 sourceId={} tableId={}", sourceId, tableId);
				throw changed();
			}
		}
		String relation = DSL.using(SQLDialect.DEFAULT)
			.render(DSL.quotedName(source.catalog(), row.schemaName(), row.tableName()));
		return new RawInputDTO(source.id(), row.id(), source.version(), row.fingerprint(), relation, table.columns());
	}

	@Override
	public void validate(AuthenticatedIdentity actor, List<RawInputDTO> inputs, String sql, List<String> parameters) {
		executeSourceQuery(actor, inputs, sql, parameters, 1, true, 1, null);
	}

	@Override
	public QueryResultDTO query(AuthenticatedIdentity actor, List<RawInputDTO> inputs, String sql,
			List<String> parameters, int limit) {
		return executeSourceQuery(actor, inputs, sql, parameters, limit, false, limit, null);
	}

	@Override
	public boolean queryBatches(AuthenticatedIdentity actor, List<RawInputDTO> inputs, String sql,
			List<String> parameters, int batchSize, int maxRows, Consumer<List<List<String>>> consumer) {
		return executeSourceQuery(actor, inputs, sql, parameters, maxRows, false, batchSize,
				java.util.Objects.requireNonNull(consumer))
			.truncated();
	}

	private QueryResultDTO executeSourceQuery(AuthenticatedIdentity actor, List<RawInputDTO> inputs, String sql,
			List<String> parameters, int limit, boolean validate, int batchSize,
			Consumer<List<List<String>>> consumer) {
		if (inputs.isEmpty() || inputs.size() > 16)
			throw new BusinessException(422, "INVALID_INPUTS", "清洗查询需要 1 至 16 个原始表输入");
		var headers = new LinkedHashMap<String, String>();
		for (var input : inputs) {
			var catalog = this.sources.activeCatalog(actor, input.sourceId());
			verify(actor, input);
			if (!sql.contains(input.relation()))
				throw changed();
			if (catalog.connector() != null)
				headers.computeIfAbsent(catalog.catalog(), key -> this.credentials.open(catalog));
		}
		LOG.debug("执行清洗查询 inputs={} parameters={} limit={}", inputs.size(), parameters.size(), limit);
		String credentials = String.join(",", headers.values());
		var result = this.client.query(sql, parameters, limit, credentials, validate, batchSize, consumer);
		for (var input : inputs)
			verify(actor, input);
		return result;
	}

	private void verify(AuthenticatedIdentity actor, RawInputDTO input) {
		if (!resolve(actor, input.sourceId(), input.tableId(), false).equals(input))
			throw changed();
	}

	private BusinessException changed() {
		return new BusinessException(409, "INPUT_CHANGED", "来源或字段结构已变化，请同步原始表并重新校验管道");
	}

}
