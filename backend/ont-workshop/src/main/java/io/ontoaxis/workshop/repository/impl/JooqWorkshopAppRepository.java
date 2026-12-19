package io.ontoaxis.workshop.repository.impl;

import java.util.Optional;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.dto.LineageNodeDTO;
import java.util.UUID;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.service.PublishedAppReferences;
import io.ontoaxis.object.service.SavedSetReferences;
import io.ontoaxis.workshop.service.WorkshopAgentReferences;
import io.ontoaxis.workshop.dto.WorkshopDefinitionDTO;
import io.ontoaxis.workshop.dto.WorkshopDetailDTO;
import io.ontoaxis.workshop.dto.WorkshopSummaryDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 应用工作定义和不可变版本。以身份源及主体隔离，发布同时更新指针和保存快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqWorkshopAppRepository extends AbstractJooqRepository
		implements PublishedAppReferences, SavedSetReferences, WorkshopAgentReferences {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqWorkshopAppRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	/**
	 * 逐条提取最新发布版的引用，未发布时读取工作稿。完整定义仅在本域内解析。
	 * @param actor 当前负责人
	 * @param limit 最大资源数量
	 * @param dependencies 提取权限范围内的依赖
	 * @return 应用名称、版本及直接依赖
	 */
	public List<LineageNodeDTO> lineage(AuthenticatedIdentity actor, int limit,
			Function<WorkshopDefinitionDTO, List<LineageInputDTO>> dependencies) {
		var nodes = new ArrayList<LineageNodeDTO>();
		try (var rows = requireDslContext()
			.resultQuery(
					"""
							select h.id,coalesce(r.release_no,h.version) as version,coalesce(r.definition,h.definition)::text as definition,
							    case when r.release_no is null then 'DRAFT' else 'PUBLISHED' end as status
							from ont_workshop_app h left join ont_workshop_release r on r.app_id=h.id and r.release_no=h.latest_release
							where h.issuer=? and h.subject=? and h.deleted_at is null
							order by h.update_time desc,h.id limit ?
							""",
					actor.issuer(), actor.subject(), limit)
			.fetchSize(16)
			.fetchLazy()) {
			for (Record row : rows) {
				var definition = JSON.readValue(row.get("definition", String.class), WorkshopDefinitionDTO.class);
				nodes.add(new LineageNodeDTO("WORKSHOP", row.get("id", String.class), definition.name(),
						row.get("version", Long.class), row.get("status", String.class),
						dependencies.apply(definition)));
			}
		}
		return List.copyOf(nodes);
	}

	private static final String SUMMARY = """
			select a.id,a.definition->>'name' as name,a.definition->>'description' as description,
			    a.version,a.latest_release as release_no,a.changed,
			    a.creator_id,a.creator,a.create_time,a.updater_id,a.updater,a.update_time
			""";

	private static final String SCOPE = """
			from ont_workshop_app a where a.issuer=? and a.subject=? and a.deleted_at is null
			""";

	private static final String SEARCH = SCOPE + """
			and position(lower(?) in lower(concat_ws(' ',a.definition->>'name',a.definition->>'description')))>0
			""";

	private static final String CURRENT_RELEASE = """
			select 1 from ont_workshop_app a
			join ont_workshop_release r on r.app_id=a.id and r.release_no=a.latest_release
			where a.issuer=? and a.subject=? and a.deleted_at is null
			""";

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 事务感知的业务库连接
	 * @param resourceAuditService 操作审计
	 */
	public JooqWorkshopAppRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "WORKSHOP_UNAVAILABLE", "应用存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 工作区主体
	 * @param query 搜索词
	 * @param page 页码
	 * @param size 每页数量
	 * @return 在数据库层过滤且稳定排序的应用摘要与总量
	 */
	public AccessPage<WorkshopSummaryDTO> findApps(AuthenticatedIdentity actor, String query, int page, int size) {
		DSLContext db = requireDslContext();
		long total = db.fetchSingle("select count(*) " + SEARCH, actor.issuer(), actor.subject(), query)
			.get(0, Long.class);
		Result<Record> records = db.fetch(SUMMARY + SEARCH + " order by a.update_time desc,a.id limit ? offset ?",
				actor.issuer(), actor.subject(), query, size, (page - 1L) * size);
		return new AccessPage<>(records.map(row -> summary(row, false)), total);
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @return 工作定义，不存在时抛出业务异常
	 */
	public WorkshopDetailDTO getDraft(AuthenticatedIdentity actor, String id) {
		return mapWorkshopDetail(
				requireDslContext().fetchOne(SUMMARY + ",a.definition::text as definition " + SCOPE + " and a.id=?",
						actor.issuer(), actor.subject(), parseUuid(id)),
				false);
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @param release 指定发布序号，零为最新发布
	 * @return 发布时的应用内容，未发布或不可见时抛出业务异常
	 */
	public WorkshopDetailDTO getRelease(AuthenticatedIdentity actor, String id, long release) {
		return mapWorkshopDetail(requireDslContext().fetchOne("""
				select a.id,r.definition->>'name' as name,r.definition->>'description' as description,
				    r.version,r.release_no,false as changed,r.creator_id,r.creator,r.create_time,
				    r.definition::text as definition
				from ont_workshop_app a join ont_workshop_release r on a.id=r.app_id
				where a.issuer=? and a.subject=? and a.deleted_at is null and a.id=?
				    and r.release_no=coalesce(nullif(?,0),a.latest_release)
				""", actor.issuer(), actor.subject(), parseUuid(id), release), true);
	}

	/**
	 * @param actor 工作区主体
	 * @param definition 新建草稿定义
	 * @return 新应用标识
	 */
	public String insert(AuthenticatedIdentity actor, WorkshopDefinitionDTO definition) {
		UUID id = UUID.randomUUID();
		int affected = requireDslContext().execute("""
				insert into ont_workshop_app(id,issuer,subject,definition,creator_id,creator,updater_id,updater)
				values(?,?,?,?::jsonb,?,?,?,?)
				""", id, actor.issuer(), actor.subject(), serialize(definition), actor.subject(), actor.recordName(),
				actor.subject(), actor.recordName());
		recordChange(affected, actor, id.toString(), "CREATE");
		return id.toString();
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @param version 预期工作版本
	 * @param definition 最新草稿内容
	 */
	public void update(AuthenticatedIdentity actor, String id, long version, WorkshopDefinitionDTO definition) {
		int affected = requireDslContext().execute("""
				update ont_workshop_app a set definition=d.definition,version=version+1,
				    changed=d.definition is distinct from (select r.definition from ont_workshop_release r
				        where r.app_id=a.id and r.release_no=a.latest_release),
				    updater_id=?,updater=?,update_time=now()
				from (select ?::jsonb as definition) d
				where a.id=? and a.issuer=? and a.subject=? and a.version=? and a.deleted_at is null
				""", actor.subject(), actor.recordName(), serialize(definition), parseUuid(id), actor.issuer(),
				actor.subject(), version);
		recordChange(affected, actor, id, "UPDATE");
	}

	/**
	 * 一条带预期版本的命令推进发布指针和追加快照，回退时保留当前草稿。
	 * @param actor 工作区主体
	 * @param summary 已校验的工作摘要
	 * @param snapshot 发布内容
	 * @param restoredFrom 来源发布序号，零表示发布草稿
	 */
	public void publish(AuthenticatedIdentity actor, WorkshopSummaryDTO summary, WorkshopDefinitionDTO snapshot,
			long restoredFrom) {
		int affected = requireDslContext().execute("""
				with next_release as (
				    update ont_workshop_app a set version=version+1,latest_release=latest_release+1,
				        changed=a.definition<>d.definition,updater_id=?,updater=?,update_time=now()
				    from (select ?::jsonb as definition) d
				    where a.id=? and a.issuer=? and a.subject=? and a.version=? and a.deleted_at is null
				    returning a.id,a.latest_release,a.version,d.definition,a.updater_id,a.updater
				)
				insert into ont_workshop_release(app_id,release_no,version,definition,creator_id,creator,restored_from)
				select id,latest_release,version,definition,updater_id,updater,nullif(?,0) from next_release
				""", actor.subject(), actor.recordName(), serialize(snapshot), parseUuid(summary.id()), actor.issuer(),
				actor.subject(), summary.version(), restoredFrom);
		recordChange(affected, actor, summary.id(), restoredFrom == 0 ? "PUBLISH" : "ROLLBACK");
	}

	/**
	 * @param actor 工作区主体
	 * @param id 应用标识
	 * @param version 预期工作版本
	 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		int affected = requireDslContext().execute("""
				update ont_workshop_app set deleted_at=now(),version=version+1,
				    updater_id=?,updater=?,update_time=now()
				where id=? and issuer=? and subject=? and version=? and deleted_at is null
				""", actor.subject(), actor.recordName(), parseUuid(id), actor.issuer(), actor.subject(), version);
		recordChange(affected, actor, id, "DELETE");
	}

	/**
	 * @param definition 待保存内容
	 * @return PostgreSQL JSONB 可接受的定义
	 */
	private String serialize(WorkshopDefinitionDTO definition) {
		String json = JSON.writeValueAsString(definition);
		if (json.contains("\\u0000"))
			throw new BusinessException(422, "WORKSHOP_INVALID", "应用配置不能包含空字符");
		return json;
	}

	/**
	 * @param row 可见范围内的数据行
	 * @param published 是否为发布版本
	 * @return 详情，不区分无权访问和记录不存在
	 */
	private WorkshopDetailDTO mapWorkshopDetail(Record row, boolean published) {
		if (row == null)
			throw new BusinessException(404, "WORKSHOP_MISSING", "应用或版本不存在或不可访问");
		return new WorkshopDetailDTO(summary(row, published),
				JSON.readValue(row.get("definition", String.class), WorkshopDefinitionDTO.class));
	}

	/**
	 * @param row 摘要数据行
	 * @param published 是否为发布版本
	 * @return 发布仅展示创建审计，草稿包含修改审计
	 */
	private WorkshopSummaryDTO summary(Record row, boolean published) {
		return new WorkshopSummaryDTO(row.get("id", String.class), row.get("name", String.class),
				row.get("description", String.class), row.get("version", Long.class), row.get("release_no", Long.class),
				row.get("changed", Boolean.class), published ? creationAudit(row) : recordAudit(row));
	}

	/**
	 * @param affected 实际写入行数
	 * @param actor 已验证的操作者
	 * @param id 应用标识
	 * @param operation 操作编码
	 */
	private void recordChange(int affected, AuthenticatedIdentity actor, String id, String operation) {
		if (affected != 1) {
			LOG.warn("应用写入冲突 appId={} operation={} affected={}", id, operation, affected);
			throw new BusinessException(409, "WORKSHOP_CONFLICT", "应用已变更，请刷新后重试");
		}
		this.resourceAuditService.record(actor, "WORKSHOP_APP", id, operation);
	}

	@Override
	public boolean usesSavedSet(AuthenticatedIdentity actor, String id) {
		return requireDslContext().fetchOne(CURRENT_RELEASE + """
				and exists(select 1 from jsonb_array_elements(r.definition->'variables') v
				    where lower(v->>'savedSetId')=?)
				limit 1
				""", actor.issuer(), actor.subject(), parseUuid(id).toString()) != null;
	}

	@Override
	public boolean usesObjectType(AuthenticatedIdentity actor, String typeId) {
		return requireDslContext().fetchOne(CURRENT_RELEASE + """
				and exists(select 1 from jsonb_array_elements(r.definition->'variables') v
				    where v->>'kind'='OBJECT_SET' and lower(v->>'typeId')=?)
				limit 1
				""", actor.issuer(), actor.subject(), parseUuid(typeId).toString()) != null;
	}

	@Override
	public boolean usesAction(AuthenticatedIdentity actor, String actionId) {
		return usesWidget(actor, "ACTION", actionId);
	}

	@Override
	public boolean usesAgent(AuthenticatedIdentity actor, String id) {
		return usesWidget(actor, "AGENT", id);
	}

	/**
	 * @param actor 负责人
	 * @param kind 引用外部资源的组件类型
	 * @param id 目标标识
	 * @return 最新生效的应用中是否仍存在组件引用
	 */
	private boolean usesWidget(AuthenticatedIdentity actor, String kind, String id) {
		return requireDslContext().fetchOne(CURRENT_RELEASE + """
				and exists(select 1 from jsonb_array_elements(r.definition->'pages') p
				    cross join lateral jsonb_array_elements(p->'sections') s
				    cross join lateral jsonb_array_elements(s->'widgets') w
				    where w->>'kind'=? and lower(w->>'refId')=?)
				limit 1
				""", actor.issuer(), actor.subject(), kind, parseUuid(id).toString()) != null;
	}

	/**
	 * @param actor 执行记录查询主体
	 * @param ids 已执行的资源标识
	 * @return 未删除且仍有权查看的资源名称
	 */
	public Map<String, String> executionNames(AuthenticatedIdentity actor, List<String> ids) {
		return requireDslContext().fetch("""
				select h.id,coalesce(r.definition,h.definition)->>'name'
				from ont_workshop_app h left join ont_workshop_release r
				    on r.app_id=h.id and r.release_no=h.latest_release
				where h.issuer=? and h.subject=? and h.deleted_at is null
				    and h.id in (select value::uuid from jsonb_array_elements_text(?::jsonb))
				""", actor.issuer(), actor.subject(), JSON.writeValueAsString(ids))
			.intoMap(row -> row.get(0, String.class), row -> row.get(1, String.class));
	}

}
