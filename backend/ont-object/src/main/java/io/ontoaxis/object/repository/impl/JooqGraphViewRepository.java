package io.ontoaxis.object.repository.impl;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.GraphQueryDTO;
import io.ontoaxis.object.dto.GraphViewDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 只持久化视图名称、类型路径、筛选条件、分页和展示模式。业务对象、路径与图快照不入表。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqGraphViewRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqGraphViewRepository.class);

	private static final String FIELDS = "id,name,definition::text as definition,table_mode,creator_id,creator,create_time";

	private static final int LIMIT = 50;

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 业务数据库，契约生成时可缺省
	 * @param resourceAuditService 提交后记录个人视图变更
	 */
	public JooqGraphViewRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "GRAPH_VIEW_STORAGE", "图分析视图暂不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 当前负责人
	 * @param startId 起点对象
	 * @return 同起点的本人配置，调用方须重新检查路径可用性
	 */
	public List<GraphViewDTO> list(AuthenticatedIdentity actor, String startId) {
		return requireDslContext().fetch("select " + FIELDS
				+ " from ont_graph_view where issuer=? and subject=? and start_id=? order by create_time desc,id limit ?",
				actor.issuer(), actor.subject(), parseUuid(startId), LIMIT)
			.map(this::view);
	}

	/**
	 * 在同一负责人和起点下串行检查配额。唯一索引同时保证并发同名请求只成功一次。
	 * @param actor 当前负责人
	 * @param name 规范化后的名称
	 * @param query 已授权的查询配置
	 * @param table 是否使用表格
	 * @return 包含创建记录的视图
	 */
	public GraphViewDTO create(AuthenticatedIdentity actor, String name, GraphQueryDTO query, boolean table) {
		var db = requireDslContext();
		var start = parseUuid(query.startId());
		db.fetch("select pg_advisory_xact_lock(hashtextextended(?,hashtextextended(?,hashtextextended(?,116))))",
				actor.issuer(), actor.subject(), start.toString());
		int count = db
			.fetchSingle("select count(*) from ont_graph_view where issuer=? and subject=? and start_id=?",
					actor.issuer(), actor.subject(), start)
			.get(0, Integer.class);
		if (count >= LIMIT) {
			LOG.warn("个人图分析视图达到上限 startId={} limit={}", start, LIMIT);
			throw new BusinessException(409, "GRAPH_VIEW_LIMIT", "同一起点最多保存 50 个视图，请先删除不需要的视图");
		}
		var row = db.fetchOne("""
				insert into ont_graph_view(id,issuer,subject,start_id,name,definition,table_mode,creator_id,creator)
				values(?,?,?,?,?,?::jsonb,?,?,?) on conflict do nothing returning
				""" + FIELDS, UUID.randomUUID(), actor.issuer(), actor.subject(), start, name,
				JSON.writeValueAsString(query), table, actor.subject(), actor.recordName());
		if (row == null) {
			LOG.debug("图分析视图重名 startId={}", start);
			throw new BusinessException(409, "GRAPH_VIEW_CONFLICT", "此起点下已有同名视图");
		}
		var saved = view(row);
		this.resourceAuditService.record(actor, "GRAPH_VIEW", saved.id(), "CREATE");
		return saved;
	}

	/**
	 * @param actor 当前负责人
	 * @param id 本人视图标识
	 */
	public void delete(AuthenticatedIdentity actor, String id) {
		if (requireDslContext().execute("delete from ont_graph_view where id=? and issuer=? and subject=?",
				parseUuid(id), actor.issuer(), actor.subject()) != 1)
			throw new BusinessException(404, "GRAPH_VIEW_MISSING", "图分析视图不存在或不可访问");
		this.resourceAuditService.record(actor, "GRAPH_VIEW", id, "DELETE");
	}

	private GraphViewDTO view(Record row) {
		return new GraphViewDTO(row.get("id", String.class), row.get("name", String.class),
				JSON.readValue(row.get("definition", String.class), GraphQueryDTO.class),
				row.get("table_mode", Boolean.class), creationAudit(row));
	}

}
