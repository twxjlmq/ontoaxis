package io.ontoaxis.aip.repository.impl;

import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.aip.dto.AgentDefinitionDTO;
import io.ontoaxis.aip.dto.AgentDetailDTO;
import io.ontoaxis.aip.dto.AgentSummaryDTO;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.service.SavedSetReferences;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 助手头记录只维护当前修订及发布指针。版本定义只写一次，不能用草稿替换历史发布内容。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAgentRepository extends AbstractJooqRepository implements SavedSetReferences {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqAgentRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	private static final String SUMMARY = """
			select a.id,v.definition->>'name' as name,v.definition->>'description' as description,
			    v.definition->>'avatar' as avatar,v.version,a.release_no,v.published_at,v.note
			""";

	private static final String CURRENT = ",a.creator_id,a.creator,a.create_time,a.updater_id,a.updater,a.update_time ";

	private static final String HISTORICAL = ",v.creator_id,v.creator,v.create_time ";

	private static final String SCOPE = """
			from ont_aip_agent a join ont_aip_agent_revision v on v.agent_id=a.id
			where a.issuer=? and a.subject=? and a.deleted_at is null
			""";

	private static final String OWNER = " where issuer=? and subject=? and id=? and deleted_at is null ";

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 业务数据库
	 * @param resourceAuditService 提交后的变更审计
	 */
	public JooqAgentRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "AGENT_UNAVAILABLE", "助手存储暂不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 本人身份
	 * @param q 助手名称或说明的关键字
	 * @param recent 是否按最近访问筛选
	 * @param published 仅展示最新发布版本
	 * @param page 页码
	 * @param size 每页数量
	 * @return 助手目录，不读取指令和变量值
	 */
	public AccessPage<AgentSummaryDTO> list(AuthenticatedIdentity actor, String q, boolean recent, boolean published,
			int page, int size) {
		var db = requireDslContext();
		String scope = SCOPE
				+ (published ? " and v.version=a.release_no and v.published_at is not null "
						: " and v.version=a.version ")
				+ """
						and position(lower(?) in lower(concat_ws(' ',v.definition->>'name',v.definition->>'description')))>0
						"""
				+ (recent ? " and a.opened_at is not null " : "");
		String order = recent ? " order by a.opened_at desc,a.id" : " order by a.update_time desc,a.id";
		long total = db.fetchSingle("select count(*) " + scope, actor.issuer(), actor.subject(), q).get(0, Long.class);
		var rows = db.fetch(SUMMARY + (published ? HISTORICAL : CURRENT) + scope + order + " limit ? offset ?",
				actor.issuer(), actor.subject(), q, size, (page - 1L) * size);
		return new AccessPage<>(rows.map(row -> summary(row, published)), total);
	}

	/**
	 * @param actor 本人身份
	 * @param id 助手标识
	 * @param page 页码
	 * @param size 每页数量
	 * @return 全部保存记录，包括未发布版本
	 */
	public AccessPage<AgentSummaryDTO> versions(AuthenticatedIdentity actor, String id, int page, int size) {
		var db = requireDslContext();
		var key = parseUuid(id);
		var head = db.fetchOne("select version from ont_aip_agent" + OWNER, actor.issuer(), actor.subject(), key);
		if (head == null)
			throw missing();
		var rows = db.fetch(SUMMARY + HISTORICAL + SCOPE + " and a.id=? order by v.version desc limit ? offset ?",
				actor.issuer(), actor.subject(), key, size, (page - 1L) * size);
		return new AccessPage<>(rows.map(row -> summary(row, true)), head.get(0, Long.class));
	}

	/**
	 * @param actor 本人身份
	 * @param id 助手标识
	 * @param version 指定的保存版本；零读取当前工作版本
	 * @param published 是否要求存在发布事实
	 * @return 当前配置或指定修订，未发布的版本不能作为正式版调用
	 */
	public AgentDetailDTO detail(AuthenticatedIdentity actor, String id, long version, boolean published) {
		boolean historical = version > 0;
		String sql = SUMMARY + (historical ? HISTORICAL : CURRENT) + ",v.definition::text as definition " + SCOPE
				+ " and a.id=? and v.version=case when ?=0 then a.version else ? end"
				+ (published ? " and v.published_at is not null" : "");
		var row = requireDslContext().fetchOne(sql, actor.issuer(), actor.subject(), parseUuid(id), version, version);
		if (row == null)
			throw missing();
		return new AgentDetailDTO(summary(row, historical),
				JSON.readValue(row.get("definition", String.class), AgentDefinitionDTO.class));
	}

	/**
	 * @param actor 本人身份
	 * @param id 助手标识，新建时为空
	 * @param version 预期工作版本
	 * @param definition 助手快照
	 * @param note 保存说明
	 * @return 助手标识
	 */
	public String save(AuthenticatedIdentity actor, String id, long version, AgentDefinitionDTO definition,
			String note) {
		var db = requireDslContext();
		UUID key = id == null ? UUID.randomUUID() : parseUuid(id);
		String json = JSON.writeValueAsString(definition);
		if (json.contains("\\u0000") || note.indexOf(0) >= 0)
			throw new BusinessException(422, "AGENT_INVALID", "助手配置不能包含空字符");
		int rows = id == null
				? db.execute("""
						insert into ont_aip_agent(id,issuer,subject,creator_id,creator,updater_id,updater)
						values(?,?,?,?,?,?,?)
						""", key, actor.issuer(), actor.subject(), actor.subject(), actor.recordName(), actor.subject(),
						actor.recordName())
				: db.execute("""
						update ont_aip_agent set version=version+1,updater_id=?,updater=?,update_time=now()
						""" + OWNER + " and version=?", actor.subject(), actor.recordName(), actor.issuer(),
						actor.subject(), key, version);
		changed(rows);
		db.execute("""
				insert into ont_aip_agent_revision(agent_id,version,definition,note,creator_id,creator)
				values(?,?,?::jsonb,?,?,?)
				""", key, version + 1, json, note, actor.subject(), actor.recordName());
		this.resourceAuditService.record(actor, "AIP_AGENT", key.toString(), id == null ? "CREATE" : "UPDATE");
		return key.toString();
	}

	/**
	 * @param actor 发布人
	 * @param id 助手标识
	 * @param version 经过校验的最新工作版本
	 */
	public void publish(AuthenticatedIdentity actor, String id, long version) {
		var db = requireDslContext();
		UUID key = parseUuid(id);
		int published = db.execute("""
				update ont_aip_agent set release_no=version,updater_id=?,updater=?,update_time=now()
				""" + OWNER + " and version=? and release_no<version", actor.subject(), actor.recordName(),
				actor.issuer(), actor.subject(), key, version);
		changed(published);
		int revisions = db.execute("""
				update ont_aip_agent_revision set published_at=now(),publisher_id=?,publisher=?
				where agent_id=? and version=? and published_at is null
				""", actor.subject(), actor.recordName(), key, version);
		changed(revisions);
		this.resourceAuditService.record(actor, "AIP_AGENT", id, "PUBLISH");
	}

	/**
	 * @param actor 本人身份
	 * @param id 助手标识
	 */
	public void open(AuthenticatedIdentity actor, String id) {
		if (requireDslContext().execute("update ont_aip_agent set opened_at=clock_timestamp()" + OWNER, actor.issuer(),
				actor.subject(), parseUuid(id)) != 1)
			throw missing();
	}

	/**
	 * @param actor 本人身份
	 * @param id 助手标识
	 * @param version 预期工作版本
	 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		changed(requireDslContext().execute("""
				update ont_aip_agent set deleted_at=now(),updater_id=?,updater=?,update_time=now()
				""" + OWNER + " and version=?", actor.subject(), actor.recordName(), actor.issuer(), actor.subject(),
				parseUuid(id), version));
		requireDslContext().execute("""
				update ont_aip_agent_run set keep_history=false,retained_question=null,retained_answer=null,
				    updater_id=?,updater=?,update_time=now()
				where agent_id=? and creator_id=? and keep_history
				""", actor.subject(), actor.recordName(), parseUuid(id), actor.subject());
		// 助手软删除时同步移除评估问题，执行指标由评估集外键级联清理。
		requireDslContext().execute("delete from ont_aip_agent_eval where agent_id=?", parseUuid(id));
		this.resourceAuditService.record(actor, "AIP_AGENT", id, "DELETE");
	}

	/**
	 * 发布应用与助手删除互斥，多个应用可并发检查同一发布助手。
	 * @param actor 主体
	 * @param id 助手标识
	 * @param deleting 删除时锁定助手头，发布应用时使用共享锁
	 */
	public void reserve(AuthenticatedIdentity actor, String id, boolean deleting) {
		if (requireDslContext().fetchOne(
				"select id from ont_aip_agent" + OWNER + (deleting ? " for update" : " for share"), actor.issuer(),
				actor.subject(), parseUuid(id)) == null)
			throw missing();
	}

	/**
	 * @param actor 本人身份
	 * @param id 助手标识
	 * @param release 指定的已发布版本
	 * @return 当前开放代次，未开启或已关闭返回零
	 */
	public long functionEpoch(AuthenticatedIdentity actor, String id, long release) {
		var row = requireDslContext().fetchOne(
				"select case when v.function_enabled then v.function_epoch else 0 end " + SCOPE
						+ " and a.id=? and v.version=? and v.published_at is not null",
				actor.issuer(), actor.subject(), parseUuid(id), release);
		if (row == null)
			throw missing();
		return row.get(0, Long.class);
	}

	/**
	 * 仅修改已锁定的正式版本，固定定义和保存人不变。重复设置同一状态不产生新的变更记录。
	 * @param actor 负责人
	 * @param id 助手标识
	 * @param release 指定发布号
	 * @param enabled 目标状态
	 */
	public void configureFunction(AuthenticatedIdentity actor, String id, long release, boolean enabled) {
		int rows = requireDslContext().execute("""
				update ont_aip_agent_revision v set function_enabled=?,function_epoch=function_epoch+1,
				    function_updated_at=clock_timestamp(),function_updater_id=?,function_updater=?
				from ont_aip_agent a where v.agent_id=a.id and a.issuer=? and a.subject=? and a.deleted_at is null
				    and a.id=? and v.version=? and v.published_at is not null and v.function_enabled<>?
				""", enabled, actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), parseUuid(id),
				release, enabled);
		if (rows == 1)
			this.resourceAuditService.record(actor, "AIP_AGENT", id, enabled ? "ENABLE_FUNCTION" : "DISABLE_FUNCTION");
	}

	/** 历史发布版仍可被固定调用，故需保护所有有效发布版中的集合。 */
	@Override
	public boolean usesSavedSet(AuthenticatedIdentity actor, String id) {
		return requireDslContext()
			.fetchSingle(
					"select exists(select 1 " + SCOPE
							+ """
									and v.published_at is not null and exists(select 1 from jsonb_array_elements(v.definition->'variables') x
									    where x->>'kind'='OBJECT_SET' and lower(x->>'setId')=?))
									""",
					actor.issuer(), actor.subject(), parseUuid(id).toString())
			.get(0, Boolean.class);
	}

	/**
	 * @param row 可见记录
	 * @param historical 是否按保存时审计展示
	 * @return 不含系统指令和工具定义的版本摘要
	 */
	private AgentSummaryDTO summary(Record row, boolean historical) {
		long version = row.get("version", Long.class);
		boolean changed = row.get("published_at") == null;
		long release = historical ? (changed ? 0 : version) : row.get("release_no", Long.class);
		return new AgentSummaryDTO(row.get("id", String.class), row.get("name", String.class),
				row.get("description", String.class), row.get("avatar", String.class), version, release, changed,
				row.get("note", String.class), historical ? creationAudit(row) : recordAudit(row));
	}

	/**
	 * @param rows 应当恰好修改当前工作版本一次
	 */
	private void changed(int rows) {
		if (rows != 1) {
			LOG.warn("助手写入时工作版本不再可用 affected={}", rows);
			throw new BusinessException(409, "AGENT_CONFLICT", "助手版本或发布状态已改变，请刷新后重试");
		}
	}

	/**
	 * @return 不区分他人资源、缺失、删除及未发布版本
	 */
	private BusinessException missing() {
		return new BusinessException(404, "AGENT_MISSING", "助手或指定的版本不存在或不可访问");
	}

}
