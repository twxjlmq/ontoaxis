package io.ontoaxis.dataconnection.service.impl;

import io.ontoaxis.dataconnection.dto.SourceSampleDTO;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.function.Function;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.config.TrinoProperties;
import io.ontoaxis.dataconnection.dto.CatalogDTO;
import io.ontoaxis.dataconnection.dto.DataSourceDTO;
import io.ontoaxis.dataconnection.dto.DatabaseConnectionDTO;
import io.ontoaxis.dataconnection.dto.SourceMetadataDTO;
import io.ontoaxis.dataconnection.integration.DatabaseConnector;
import io.ontoaxis.dataconnection.integration.DatabaseTarget;
import io.ontoaxis.dataconnection.integration.SourceCredentials;
import io.ontoaxis.dataconnection.integration.TrinoMetadataClient;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;

/**
 * 编排动态目录的部署、试连和保存，远程操作不占用业务事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DynamicCatalogService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DynamicCatalogService.class);

	private final Semaphore capacity = new Semaphore(2);

	private final TrinoProperties trinoProperties;

	private final SourceCredentials sourceCredentials;

	private final TrinoMetadataClient trinoMetadataClient;

	private final DataSourceService dataSourceService;

	/** 装配受控目标、凭据、目录执行及事务持久化。 */
	public DynamicCatalogService(TrinoProperties trinoProperties, SourceCredentials sourceCredentials,
			TrinoMetadataClient trinoMetadataClient, DataSourceService dataSourceService) {
		this.trinoProperties = trinoProperties;
		this.sourceCredentials = sourceCredentials;
		this.trinoMetadataClient = trinoMetadataClient;
		this.dataSourceService = dataSourceService;
	}

	/**
	 * @param input 当次输入，不写入业务库
	 * @return 临时目录中的可见模式数量
	 */
	public int test(DatabaseConnectionDTO input) {
		if (!capacity.tryAcquire())
			throw busy();
		try {
			long start = System.nanoTime();
			var binding = install(input, true);
			try {
				int count = browse(binding, "", "").size();
				LOG.info("数据库试连成功 catalog={} connector={} schemas={} elapsedMs={}", binding.catalog(),
						binding.connector(), count, (System.nanoTime() - start) / 1_000_000);
				return count;
			}
			finally {
				cleanup(binding);
			}
		}
		finally {
			capacity.release();
		}
	}

	/**
	 * 创建独立目录。验证和数据库提交均成功后才保留目录。
	 * @param actor 当前负责人
	 * @param name 数据源名称
	 * @param purpose 业务用途
	 * @param input 原始连接表单
	 * @return 已提交的数据源摘要
	 */
	public DataSourceDTO create(AuthenticatedIdentity actor, String name, String purpose, DatabaseConnectionDTO input) {
		return publish(input, binding -> dataSourceService.create(actor, name, binding, purpose));
	}

	/**
	 * 仅在编辑时读取账号，列表与详情无需解密凭据。
	 * @param actor 当前身份
	 * @param id 数据源标识
	 * @param version 打开编辑页时的版本
	 * @param connector 数据库类型
	 * @return 已保存的数据库账号
	 */
	public String editUsername(AuthenticatedIdentity actor, String id, long version, String connector) {
		CatalogDTO binding = this.dataSourceService.editableCatalog(actor, id, version, connector);
		if (binding.connector() == null)
			throw new BusinessException(400, "STATIC_CATALOG", "静态目录没有可回填的数据库账号");
		LOG.debug("读取编辑用数据库账号 sourceId={} version={}", id, version);
		return this.sourceCredentials.username(binding);
	}

	/**
	 * @param actor 当前身份
	 * @param id 数据源标识
	 * @param version 编辑时的版本
	 * @param input 新连接参数
	 * @return 临时目录中的可见模式数量
	 */
	public int testUpdate(AuthenticatedIdentity actor, String id, long version, DatabaseConnectionDTO input) {
		var previous = dataSourceService.editableCatalog(actor, id, version, input.connector());
		int count = test(resolveAccount(previous, input));
		dataSourceService.editableCatalog(actor, id, version, input.connector());
		return count;
	}

	/**
	 * 先建新目录并验证。只有保存事务成功返回后才能卸载旧动态目录。
	 * @param actor 当前身份
	 * @param id 数据源标识
	 * @param name 名称
	 * @param purpose 用途
	 * @param version 预期版本
	 * @param input 新的连接信息，未修改时为空
	 * @return 编辑后的数据源
	 */
	public DataSourceDTO update(AuthenticatedIdentity actor, String id, String name, String purpose, long version,
			DatabaseConnectionDTO input) {
		if (input == null)
			return dataSourceService.update(actor, id, name, purpose, version, null);
		var previous = dataSourceService.editableCatalog(actor, id, version, input.connector());
		var updated = publish(resolveAccount(previous, input),
				binding -> dataSourceService.update(actor, id, name, purpose, version, binding));
		if (previous.connector() != null)
			cleanup(previous);
		return updated;
	}

	/** 旧调用方未传参数时保留已有值。仅允许在原动态目标上复用凭据。 */
	private DatabaseConnectionDTO resolveAccount(CatalogDTO previous, DatabaseConnectionDTO input) {
		if (input.parameters() == null) {
			input = new DatabaseConnectionDTO(input.connector(), input.host(), input.port(), input.database(),
					input.username(), input.password(), previous.parameters());
		}
		if (!input.username().isBlank())
			return input;
		// MySQL 的凭据绑定到实例。仅改变浏览范围时仍须用原地址解密，部署时再绑定新地址。
		String endpoint = input.host() + ":" + input.port();
		boolean sameTarget = DatabaseConnector.MYSQL.code().equals(previous.connector())
				? endpoint.equals(previous.address()) || previous.address().startsWith(endpoint + "/")
				: (endpoint + "/" + input.database()).equals(previous.address());
		if (previous.connector() == null || !previous.connector().equals(input.connector()) || !sameTarget)
			throw new BusinessException(400, "ACCOUNT_REQUIRED", "连接目标变更时请重新输入账号和密码");
		return sourceCredentials.reuse(previous, input);
	}

	/** 创建和编辑共用部署流程，校验或提交失败只清理候选目录。 */
	private DataSourceDTO publish(DatabaseConnectionDTO input, Function<CatalogDTO, DataSourceDTO> persist) {
		if (!capacity.tryAcquire())
			throw busy();
		try {
			long start = System.nanoTime();
			var binding = install(input, false);
			try {
				browse(binding, "", "");
				DataSourceDTO saved = persist.apply(binding);
				LOG.info("动态目录已提交 sourceId={} catalog={} connector={} version={} elapsedMs={}", saved.id(),
						binding.catalog(), binding.connector(), saved.version(),
						(System.nanoTime() - start) / 1_000_000);
				return saved;
			}
			catch (RuntimeException ex) {
				LOG.debug("撤销候选目录 catalog={} cause={}", binding.catalog(),
						ex instanceof BusinessException business ? business.code() : ex.getClass().getSimpleName());
				cleanup(binding);
				throw ex;
			}
		}
		finally {
			capacity.release();
		}
	}

	/**
	 * @return 超出并发上限的错误
	 */
	private BusinessException busy() {
		var failure = new BusinessException(429, "CATALOG_BUSY", "同时创建或测试的连接过多，请稍后重试");
		LOG.warn("动态目录并发已满 stage=admission code=CATALOG_BUSY", failure);
		return failure;
	}

	/** 仅允许服务端随机目录名，用户输入不能决定覆盖或删除的对象。 */
	private CatalogDTO install(DatabaseConnectionDTO input, boolean temporary) {
		if (input.username().isBlank() || input.password().isEmpty()) {
			var failure = new BusinessException(400, "ACCOUNT_REQUIRED", "请填写数据库账号和密码");
			LOG.warn("数据库认证信息不完整 stage=account usernameProvided={} passwordProvided={} code=ACCOUNT_REQUIRED",
					!input.username().isBlank(), !input.password().isEmpty(), failure);
			throw failure;
		}
		DatabaseConnector type = DatabaseConnector.require(input.connector());
		String id = (temporary ? "oa_test_" : "oa_src_") + UUID.randomUUID().toString().replace("-", "");
		LOG.debug(
				"准备动态目录 catalog={} operation={} connector={} host={} port={} database={} username={} "
						+ "passwordProvided={} parameters={}",
				id, temporary ? "TEST" : "PUBLISH", type.code(), input.host(), input.port(),
				type == DatabaseConnector.MYSQL && input.database().isEmpty() ? "(实例级连接)" : input.database(),
				input.username(), !input.password().isEmpty(),
				input.parameters() == null ? 0 : input.parameters().size());
		String endpoint = DatabaseTarget.endpoint(id, trinoProperties, input);
		String url;
		try {
			url = type.url(endpoint, input.database(), input.parameters());
		}
		catch (BusinessException ex) {
			LOG.warn("数据库连接配置无效 stage=jdbc catalog={} connector={} code={}", id, type.code(), ex.code(), ex);
			throw ex;
		}
		// 只记录已通过驱动参数校验的非认证参数，不拼装或记录完整 JDBC URL。
		if (LOG.isTraceEnabled() && input.parameters() != null)
			input.parameters()
				.forEach((key, value) -> LOG.trace("数据库连接参数 catalog={} parameterName={} parameterValue={}", id, key,
						value));
		String address = endpoint + (input.database().isEmpty() ? "" : "/" + input.database());
		var binding = sourceCredentials.seal(id, address, input);
		trinoMetadataClient.install(binding, url);
		return binding;
	}

	/** 清理失败时仅记录服务端生成的目录标识，以便运维对账。 */
	private void cleanup(CatalogDTO binding) {
		try {
			trinoMetadataClient.drop(binding.catalog());
		}
		catch (BusinessException ex) {
			// DROP 请求失败已由 Trino 客户端记录，保留原业务结果。
			if ("INVALID_CATALOG".equals(ex.code()))
				LOG.warn("拒绝清理非托管目录 code={}", ex.code(), ex);
		}
		catch (RuntimeException ex) {
			LOG.warn("动态目录清理未完成 catalog={} cause={}", binding.catalog(), ex);
		}
	}

	/**
	 * @param actor 登录身份
	 * @param id 数据源标识
	 * @param schema 模式
	 * @param table 表名
	 * @return 读取后再次校验状态的元数据
	 */
	public List<SourceMetadataDTO> metadata(AuthenticatedIdentity actor, String id, String schema, String table) {
		var binding = dataSourceService.activeCatalog(actor, id);
		LOG.debug("浏览数据库元数据 catalog={} level={}", binding.catalog(),
				schema.isEmpty() ? "SCHEMAS" : table.isEmpty() ? "TABLES" : "COLUMNS");
		var rows = browse(binding, schema, table);
		if (!binding.catalog().equals(dataSourceService.activeCatalog(actor, id).catalog()))
			throw new BusinessException(409, "CATALOG_CHANGED", "连接已更新，请重新浏览");
		return rows;
	}

	/** 读取临时样例，返回前再次确认目录未更换且来源仍启用。 */
	public SourceSampleDTO sample(AuthenticatedIdentity actor, String id, String schema, String table) {
		var binding = dataSourceService.activeCatalog(actor, id);
		var result = trinoMetadataClient.sample(binding, schema, table,
				binding.connector() == null ? "" : sourceCredentials.open(binding));
		if (!binding.catalog().equals(dataSourceService.activeCatalog(actor, id).catalog()))
			throw new BusinessException(409, "CATALOG_CHANGED", "连接已更新，请重新浏览");
		return result;
	}

	/** 区分已有静态目录与使用请求凭据的动态目录。 */
	private List<SourceMetadataDTO> browse(CatalogDTO binding, String schema, String table) {
		if (binding.connector() == null)
			return trinoMetadataClient.browse(binding.catalog(), schema, table);
		return trinoMetadataClient.browseDynamic(binding, schema, table, sourceCredentials.open(binding));
	}

}
