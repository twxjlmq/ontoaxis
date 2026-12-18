package io.ontoaxis.dataconnection.service.impl;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.config.TrinoProperties;
import io.ontoaxis.dataconnection.dto.RawTableDTO;
import io.ontoaxis.dataconnection.dto.RawTablePullDTO;
import io.ontoaxis.dataconnection.dto.RawTableSummaryDTO;
import io.ontoaxis.dataconnection.dto.SourceMetadataDTO;
import io.ontoaxis.dataconnection.entity.OntDataSource;
import io.ontoaxis.dataconnection.entity.OntRawTable;
import io.ontoaxis.dataconnection.repository.DataSourceRepository;
import io.ontoaxis.dataconnection.repository.RawTableRepository;
import io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理数据源内的原始表登记，离线查询和删除不依赖源库的可用性。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class RawTableService {

	private static final SafeLogger LOG = SafeLogger.getLogger(RawTableService.class);

	private final JpaSourceWriteRepository writes;

	private final Optional<DataSourceRepository> sources;

	private final Optional<RawTableRepository> tables;

	private final SourceActivityService history;

	private final TrinoProperties connections;

	/**
	 * 无存储配置时仍允许应用启动，访问时返回受控错误。
	 * @param sources 数据源仓储
	 * @param tables 原始表仓储
	 * @param history 数据源活动记录
	 * @param connections 旧目录配置
	 * @param writes 接入资源写入仓储
	 */
	public RawTableService(Optional<DataSourceRepository> sources, Optional<RawTableRepository> tables,
			SourceActivityService history, TrinoProperties connections, JpaSourceWriteRepository writes) {
		this.writes = writes;
		this.history = history;
		this.sources = sources;
		this.tables = tables;
		this.connections = connections;
	}

	private BusinessException unavailable() {
		return new BusinessException(503, "RAW_TABLE_UNAVAILABLE", "原始表存储不可用");
	}

	private RawTableRepository tables() {
		return this.tables.orElseThrow(this::unavailable);
	}

	/** 只在最终写入时锁住数据源，防止校验后连接被替换。 */
	private OntDataSource source(AuthenticatedIdentity actor, String sourceId, boolean lock) {
		String id = UuidIdentifier.normalize(sourceId);
		DataSourceRepository repository = this.sources.orElseThrow(this::unavailable);
		OntDataSource source = (lock ? repository.lockForStructure(id, actor.issuer(), actor.subject())
				: repository.findByIdAndIssuerAndSubject(id, actor.issuer(), actor.subject()))
			.orElseThrow(() -> new BusinessException(404, "SOURCE_MISSING", "数据源不存在"));
		if (source.isResource())
			throw new BusinessException(400, "INVALID_SOURCE_TYPE", "仅数据库来源支持原始表");
		return source;
	}

	private OntRawTable table(String sourceId, String id) {
		return tables().findBySourceIdAndId(sourceId, UuidIdentifier.normalize(id))
			.orElseThrow(() -> new BusinessException(404, "RAW_TABLE_MISSING", "原始表不存在"));
	}

	/**
	 * 按登录身份搜索已登记的原始表，跨来源查询不访问外部数据库。
	 * @param actor 当前负责人
	 * @param sourceId 可选的来源标识，空值表示不限来源
	 * @param query 数据源、库或表名关键字
	 * @param page 页码，从一开始
	 * @param size 每页条数
	 * @return 当前页与相同授权范围内的总数
	 */
	@Transactional(readOnly = true)
	public AccessPage<RawTableSummaryDTO> listOwned(AuthenticatedIdentity actor, String sourceId, String query,
			int page, int size) {

		io.ontoaxis.core.pagination.PageRequest.validateSearch(query, page, size);
		String filter = sourceId == null || sourceId.isBlank() ? "" : UuidIdentifier.normalize(sourceId);
		Page<RawTableSummaryDTO> result = tables().searchOwned(actor.issuer(), actor.subject(), filter, query.strip(),
				PageRequest.of(page - 1, size));
		LOG.trace("查询原始表登记 sourceId={} page={} size={} total={}", filter, page, size, result.getTotalElements());
		return new AccessPage<>(result.map(this::resolveConnector).getContent(), result.getTotalElements());
	}

	/**
	 * 从本地配置补足旧目录的连接器，配置删除后仍可查看表结构。
	 * @param row 已通过来源归属校验的登记摘要
	 * @return 包含连接器的摘要，失效的旧目录返回空连接器
	 */
	private RawTableSummaryDTO resolveConnector(RawTableSummaryDTO row) {
		if (row.connector() != null) {
			return row;
		}
		TrinoProperties.Catalog legacy = this.connections.catalogs().get(row.catalog());
		return new RawTableSummaryDTO(row.table(), row.sourceId(), row.sourceName(), row.sourceEnabled(),
				row.sourceVersion(), row.catalog(), legacy == null ? "" : legacy.connector());
	}

	/** 分页搜索指定来源已拉取的表，列表不加载字段正文。 */
	@Transactional(readOnly = true)
	public AccessPage<RawTableDTO> list(AuthenticatedIdentity actor, String sourceId, String query, int page,
			int size) {
		String id = source(actor, sourceId, false).getId();
		Page<RawTableDTO> result = tables().search(id, query.strip(), PageRequest.of(page - 1, size));
		return new AccessPage<>(result.getContent(), result.getTotalElements());
	}

	/**
	 * @return 最后一次成功保存的结构，不访问 Trino
	 */
	@Transactional(readOnly = true)
	public List<SourceMetadataDTO> fields(AuthenticatedIdentity actor, String sourceId, String id) {
		return table(source(actor, sourceId, false).getId(), id).columns();
	}

	/** 在同一读取事务内确定登记路径与字段，调用方不跨事务修改实体。 */
	@Transactional(readOnly = true)
	public OntRawTable registered(AuthenticatedIdentity actor, String sourceId, String tableId) {
		return table(source(actor, sourceId, false).getId(), tableId);
	}

	/** 仅投影当前模式的登记名称，与 Trino 元数据数量上限一致。 */
	@Transactional(readOnly = true)
	public List<String> names(AuthenticatedIdentity actor, String sourceId, String schema) {
		return tables().names(source(actor, sourceId, false).getId(), schema, PageRequest.of(0, 10000));
	}

	/** 拉取前拒绝重复登记、过期请求及路径替换。 */
	@Transactional(readOnly = true)
	public void checkPull(AuthenticatedIdentity actor, String sourceId, RawTablePullDTO request) {
		checkTarget(source(actor, sourceId, false), request);
	}

	/** 写入前在同一事务中再次检查来源版本和登记版本。 */
	@Transactional
	public RawTableDTO save(AuthenticatedIdentity actor, String sourceId, RawTablePullDTO request,
			List<SourceMetadataDTO> fields) {
		OntDataSource source = source(actor, sourceId, true);
		OntRawTable target = checkTarget(source, request)
			.orElseGet(() -> new OntRawTable(source.getId(), request.schemaName(), request.tableName()));
		String changes = request.id() == null ? "" : fieldChanges(target.columns(), fields);
		target.replace(fields);
		if (request.id() == null)
			RecordAuditUtils.created(target, actor);
		else
			RecordAuditUtils.updated(target, actor);
		var saved = writes.save(tables(), actor, target, request.id() == null).summary();
		history.table(actor, source.getId(), request.sourceVersion(), request.id() == null ? "拉取原始表" : "同步结构",
				saved.schemaName() + "." + saved.tableName() + " · " + saved.fieldCount() + " 个字段" + changes);
		return saved;
	}

	/** 对比同一表的有序结构，只记录差异数量，不复制整份字段历史。 */
	private String fieldChanges(List<SourceMetadataDTO> before, List<SourceMetadataDTO> after) {
		if (before.equals(after))
			return " · 结构未变化";
		var types = new java.util.HashMap<String, String>();
		for (var field : before)
			types.put(field.name(), field.type());
		int added = 0, changed = 0;
		for (var field : after) {
			String type = types.remove(field.name());
			if (type == null)
				added++;
			else if (!type.equals(field.type()))
				changed++;
		}
		if (added == 0 && changed == 0 && types.isEmpty())
			return " · 字段顺序变化";
		return " · 新增 " + added + "，移除 " + types.size() + "，类型变化 " + changed;
	}

	/** 唯一约束处理并发新增，乐观锁保护同一登记的并发同步和删除。 */
	private Optional<OntRawTable> checkTarget(OntDataSource source, RawTablePullDTO request) {
		source.checkVersion(request.sourceVersion());
		if (!source.isEnabled())
			throw new BusinessException(409, "SOURCE_DISABLED", "数据源已停用");
		if ((request.id() == null) != (request.version() == null))
			throw new BusinessException(400, "INVALID_RAW_TABLE", "同步时请提供原始表标识及版本");
		if (request.id() == null) {
			if (tables().existsBySourceIdAndSchemaNameAndTableName(source.getId(), request.schemaName(),
					request.tableName()))
				throw new BusinessException(409, "RAW_TABLE_EXISTS", "已拉取该表，请在原始表列表中同步结构");
			return Optional.empty();
		}
		OntRawTable existing = table(source.getId(), request.id());
		RawTableDTO current = existing.summary();
		if (current.version() != request.version() || !current.schemaName().equals(request.schemaName())
				|| !current.tableName().equals(request.tableName()))
			throw new BusinessException(409, "RAW_TABLE_CHANGED", "原始表已变化，请刷新后重试");
		return Optional.of(existing);
	}

	/** 在规则发布事务中持有来源和原始表的行锁，复核远程校验后的依赖版本。 */
	@Transactional
	public void retain(AuthenticatedIdentity actor, String sourceId, String tableId, long sourceVersion,
			String fingerprint, String flowId, long release) {
		var source = source(actor, sourceId, true);
		source.checkVersion(sourceVersion);
		var row = locked(source.getId(), tableId).summary();
		if (!source.isEnabled() || !row.fingerprint().equals(fingerprint))
			throw new BusinessException(409, "INPUT_CHANGED", "来源或结构发生变化，请重新确认");
		tables().retain(row.id(), flowId, release, RecordAuditUtils.actorId(actor), actor.recordName());
		LOG.debug("保留原始表引用 tableId={} flowId={} release={}", tableId, flowId, release);
	}

	private OntRawTable locked(String sourceId, String id) {
		return tables().lockRegistration(sourceId, UuidIdentifier.normalize(id))
			.orElseThrow(() -> new BusinessException(404, "RAW_TABLE_MISSING", "原始表不存在"));
	}

	/** 只移除未被发布版本引用的本地登记及字段，无源端写入。 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String sourceId, String id, long version) {
		var source = source(actor, sourceId, false);
		OntRawTable existing = locked(source.getId(), id);
		if (tables().referenced(existing.getId()))
			throw new BusinessException(409, "RAW_TABLE_REFERENCED", "已有发布的管道版本引用该原始表，无法删除");
		if (existing.summary().version() != version)
			throw new BusinessException(409, "RAW_TABLE_CHANGED", "原始表已变化，请刷新后重试");
		LOG.info("删除原始表登记 sourceId={} rawTableId={}", sourceId, existing.getId());
		var row = existing.summary();
		writes.delete(tables(), actor, existing);
		history.table(actor, source.getId(), source.getVersion(), "删除登记", row.schemaName() + "." + row.tableName());
	}

}
