package io.ontoaxis.logic.repository.impl;

import java.util.Set;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicDetailDTO;
import io.ontoaxis.logic.dto.LogicSummaryDTO;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.dto.LineageNodeDTO;
import java.util.UUID;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 用 jOOQ 维护按负责人隔离的 JSONB 函数定义。目录只读取摘要，发布快照从同一事务更新的记录生成。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqLogicCatalogRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	/**
	 * 逐条提取最新发布版的引用，未发布时读取工作稿。完整定义仅在本域内解析。
	 * @param actor 当前负责人
	 * @param limit 最大资源数量
	 * @param dependencies 提取权限范围内的依赖
	 * @return 函数名称、版本及直接依赖
	 */
	public List<LineageNodeDTO> lineage(AuthenticatedIdentity actor, int limit,
			Function<LogicDefinitionDTO, List<LineageInputDTO>> dependencies) {
		var nodes = new ArrayList<LineageNodeDTO>();
		try (var rows = requireDslContext()
			.resultQuery(
					"""
							select h.id,coalesce(r.release_no,h.version) as version,coalesce(r.definition,h.definition)::text as definition,
							    case when r.release_no is null then 'DRAFT' else 'PUBLISHED' end as status
							from ont_logic_function h left join ont_logic_release r on r.function_id=h.id and r.release_no=h.latest_release
							where h.issuer=? and h.subject=? and h.deleted_at is null
							order by h.update_time desc,h.id limit ?
							""",
					actor.issuer(), actor.subject(), limit)
			.fetchSize(16)
			.fetchLazy()) {
			for (Record row : rows) {
				var definition = JSON.readValue(row.get("definition", String.class), LogicDefinitionDTO.class);
				nodes.add(new LineageNodeDTO("FUNCTION", row.get("id", String.class), definition.name(),
						row.get("version", Long.class), row.get("status", String.class),
						dependencies.apply(definition)));
			}
		}
		return List.copyOf(nodes);
	}

	private static final int MAX_DEFINITION_BYTES = 512 * 1024;

	private static final String SUMMARY = """
			select f.id, f.code, f.definition->>'name' as name, f.definition->>'description' as description,
			    coalesce(f.owner_name,f.subject) as owner, f.version, f.latest_release,
			    f.version<>f.published_version as changed,
			    f.creator_id, f.creator, f.create_time, f.updater_id, f.updater, f.update_time
			""";

	private static final String SCOPE = """
			from ont_logic_function f where f.issuer=? and f.subject=? and f.deleted_at is null
			""";

	private static final String FILTER = """
			and position(lower(?) in lower(concat_ws(' ',f.code,f.definition->>'name',f.definition->>'description')))>0
			""";

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 当前事务的数据库上下文
	 * @param resourceAuditService 资源变更审计
	 */
	public JooqLogicCatalogRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "LOGIC_UNAVAILABLE", "函数存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 负责人
	 * @param query 名称、API 名称或说明关键字
	 * @param page 页码
	 * @param size 每页条数
	 * @return 当前用户可访问的函数及总数
	 */
	public AccessPage<LogicSummaryDTO> list(AuthenticatedIdentity actor, String query, int page, int size) {
		DSLContext db = this.requireDslContext();
		long count = db.fetchSingle("select count(*) " + SCOPE + FILTER, actor.issuer(), actor.subject(), query)
			.get(0, Long.class);
		Result<Record> rows = db.fetch(SUMMARY + SCOPE + FILTER + " order by f.update_time desc, f.id limit ? offset ?",
				actor.issuer(), actor.subject(), query, size, (page - 1L) * size);
		return new AccessPage<>(rows.map(row -> this.mapSummary(row, false)), count);
	}

	/**
	 * @param actor 负责人
	 * @param id 函数标识
	 * @return 当前函数摘要
	 */
	public LogicSummaryDTO summary(AuthenticatedIdentity actor, String id) {
		Record row = this.requireDslContext()
			.fetchOne(SUMMARY + SCOPE + " and f.id=?", actor.issuer(), actor.subject(), this.parseUuid(id));
		return this.mapSummary(row, false);
	}

	/**
	 * @param actor 负责人
	 * @param id 函数标识
	 * @param release 不可变发布序号，零表示工作定义
	 * @return 所选版本的定义及其对应摘要
	 */
	public LogicDetailDTO detail(AuthenticatedIdentity actor, String id, long release) {
		DSLContext db = this.requireDslContext();
		UUID key = this.parseUuid(id);
		Record row = release == 0
				? db.fetchOne(SUMMARY + ", f.definition::text as definition " + SCOPE + " and f.id=?", actor.issuer(),
						actor.subject(), key)
				: db.fetchOne(
						"""
								select f.id, f.code, r.definition->>'name' as name, r.definition->>'description' as description,
								    coalesce(f.owner_name,f.subject) as owner, r.version, r.release_no as latest_release, false as changed,
								    r.creator_id, r.creator, r.create_time, r.definition::text as definition
								from ont_logic_function f join ont_logic_release r on r.function_id=f.id
								where f.issuer=? and f.subject=? and f.id=? and f.deleted_at is null and r.release_no=?
								""",
						actor.issuer(), actor.subject(), key, release);
		LogicSummaryDTO summary = this.mapSummary(row, release > 0);
		return new LogicDetailDTO(summary,
				JSON.readValue(row.get("definition", String.class), LogicDefinitionDTO.class));
	}

	/**
	 * @param actor 负责人
	 * @param id 函数标识
	 * @param version 工作定义版本，零表示新建
	 * @param definition 工作定义，可包含尚未完成的计算块
	 */
	public void write(AuthenticatedIdentity actor, String id, long version, LogicDefinitionDTO definition) {
		String json = JSON.writeValueAsString(definition);
		if (json.getBytes(StandardCharsets.UTF_8).length > MAX_DEFINITION_BYTES) {
			throw new BusinessException(422, "LOGIC_LIMIT", "函数定义不能超过 512 KiB");
		}
		if (json.contains("\\u0000")) {
			throw new BusinessException(422, "LOGIC_INVALID", "函数定义不能包含空字符");
		}
		DSLContext db = this.requireDslContext();
		UUID key = this.parseUuid(id);
		int affected;
		try {
			affected = version == 0
					? db.execute("""
							insert into ont_logic_function(id,issuer,subject,owner_name,code,definition,
							    creator_id,creator,updater_id,updater)
							values(?,?,?,?,?,?::jsonb,?,?,?,?)
							""", key, actor.issuer(), actor.subject(), actor.recordName(), definition.code(), json,
							actor.subject(), actor.recordName(), actor.subject(), actor.recordName())
					: db.execute("""
							update ont_logic_function set code=?,definition=?::jsonb,version=version+1,
							    updater_id=?,updater=?,update_time=now()
							where id=? and issuer=? and subject=? and version=? and deleted_at is null
							""", definition.code(), json, actor.subject(), actor.recordName(), key, actor.issuer(),
							actor.subject(), version);
		}
		catch (DuplicateKeyException exception) {
			throw new BusinessException(409, "DUPLICATE_LOGIC", "函数 API 名称已存在", exception);
		}
		this.requireChange(affected);
		this.resourceAuditService.record(actor, "LOGIC_FUNCTION", id, version == 0 ? "CREATE" : "UPDATE");
	}

	/**
	 * 根据校验时的版本更新并生成快照，期间如有并发变更则拒绝发布。
	 * @param actor 负责人
	 * @param id 函数标识
	 * @param version 经验证的工作定义版本
	 */
	public void publish(AuthenticatedIdentity actor, String id, long version) {
		DSLContext db = this.requireDslContext();
		UUID key = this.parseUuid(id);
		this.requireChange(db.execute(
				"""
						update ont_logic_function set latest_release=latest_release+1,version=version+1,published_version=version+1,
						    updater_id=?,updater=?,update_time=now()
						where id=? and issuer=? and subject=? and version=? and version>published_version and deleted_at is null
						""",
				actor.subject(), actor.recordName(), key, actor.issuer(), actor.subject(), version));
		this.requireChange(db.execute("""
				insert into ont_logic_release(function_id,release_no,version,definition,creator_id,creator)
				select id,latest_release,version,definition,updater_id,updater from ont_logic_function
				where id=? and issuer=? and subject=? and version=? and deleted_at is null
				""", key, actor.issuer(), actor.subject(), version + 1));
		this.resourceAuditService.record(actor, "LOGIC_FUNCTION", id, "PUBLISH");
	}

	/**
	 * @param actor 负责人
	 * @param id 函数标识
	 * @param version 预期版本
	 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		this.requireChange(this.requireDslContext()
			.execute(
					"""
							update ont_logic_function set deleted_at=now(),version=version+1,updater_id=?,updater=?,update_time=now()
							where id=? and issuer=? and subject=? and version=? and latest_release=0 and deleted_at is null
							""",
					actor.subject(), actor.recordName(), this.parseUuid(id), actor.issuer(), actor.subject(), version));
		this.resourceAuditService.record(actor, "LOGIC_FUNCTION", id, "DELETE");
	}

	/**
	 * @param row 当前工作定义或发布快照
	 * @param historical 是否读取指定发布版本
	 * @return 对应版本的摘要和审计信息
	 */
	private LogicSummaryDTO mapSummary(Record row, boolean historical) {
		if (row == null) {
			throw new BusinessException(404, "LOGIC_MISSING", "函数或指定版本不存在或不可访问");
		}
		return new LogicSummaryDTO(row.get("id", String.class), row.get("code", String.class),
				row.get("name", String.class), row.get("description", String.class), row.get("owner", String.class),
				row.get("version", Long.class), row.get("latest_release", Long.class),
				row.get("changed", Boolean.class), historical ? creationAudit(row) : recordAudit(row));
	}

	/**
	 * @param affected 满足负责人、状态和版本条件的更新行数
	 */
	private void requireChange(int affected) {
		if (affected != 1) {
			throw new BusinessException(409, "LOGIC_CONFLICT", "函数版本已变更，请刷新重试");
		}
	}

	/**
	 * @param actor 执行记录查询主体
	 * @param ids 已执行的资源标识
	 * @return 未删除且仍有权查看的资源名称
	 */
	public Map<String, String> executionNames(AuthenticatedIdentity actor, List<String> ids) {
		return requireDslContext().fetch("""
				select h.id,coalesce(r.definition,h.definition)->>'name'
				from ont_logic_function h left join ont_logic_release r
				    on r.function_id=h.id and r.release_no=h.latest_release
				where h.issuer=? and h.subject=? and h.deleted_at is null
				    and h.id in (select value::uuid from jsonb_array_elements_text(?::jsonb))
				""", actor.issuer(), actor.subject(), JSON.writeValueAsString(ids))
			.intoMap(row -> row.get(0, String.class), row -> row.get(1, String.class));
	}

	/**
	 * 只搜索发布快照的名称和编码，草稿及对象集合签名不进入结果。
	 * @param actor 当前执行人
	 * @param query 名称或编码
	 * @param versions 允许的「函数标识:发布序号」，空集合不授权，个人调用传 null
	 * @param page 从一开始的页码
	 * @param size 单页条数
	 * @return 可调用的标量函数及总量
	 */
	public AccessPage<LogicSummaryDTO> publishedScalars(AuthenticatedIdentity actor, String query, Set<String> versions,
			int page, int size) {
		var db = requireDslContext();
		String scope = """
				from ont_logic_function f join ont_logic_release r on r.function_id=f.id
				where f.issuer=? and f.subject=? and f.deleted_at is null
				and ((?::jsonb is null and r.release_no=f.latest_release)
				    or jsonb_exists(?::jsonb, f.id::text || ':' || r.release_no::text))
				and r.definition->>'outputType' in ('STRING','BOOLEAN','NUMBER','DATE')
				and not exists (select 1 from jsonb_array_elements(r.definition->'inputs') i
				    where i->>'type' not in ('STRING','BOOLEAN','NUMBER','DATE'))
				and position(lower(?) in lower(concat_ws(' ',r.definition->>'code',r.definition->>'name')))>0
				""";
		String allowed = versions == null ? null : JSON.writeValueAsString(versions);
		long total = db
			.fetchSingle("select count(*) " + scope, actor.issuer(), actor.subject(), allowed, allowed, query)
			.get(0, Long.class);
		var rows = db.fetch("""
				select f.id,r.definition->>'code' as code,r.definition->>'name' as name,'' as description,
				    '' as owner,r.version,r.release_no as latest_release,false as changed,
				    r.creator_id,r.creator,r.create_time
				""" + scope + " order by f.id,r.release_no desc limit ? offset ?", actor.issuer(), actor.subject(),
				allowed, allowed, query, size, (page - 1L) * size);
		return new AccessPage<>(rows.map(row -> mapSummary(row, true)), total);
	}

}
