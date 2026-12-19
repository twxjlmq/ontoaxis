package io.ontoaxis.aip.repository.impl;

import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.service.AgentReferences;
import io.ontoaxis.aip.dto.AiLogicDetailDTO;
import io.ontoaxis.aip.dto.AiLogicSummaryDTO;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * AI 函数头记录只维护当前修订及发布指针。版本定义只写一次，不能用草稿替换历史发布内容。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAiLogicRepository extends AbstractJooqRepository implements AgentReferences {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqAiLogicRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	@Override
	public boolean usesAgent(AuthenticatedIdentity actor, String id) {
		// 所有发布过的修订仍可按版本调用，直到删除函数。
		return requireDslContext().fetchSingle("""
				select exists(
				select 1 from ont_aip_logic a join ont_aip_logic_revision v on a.id=v.logic_id
				where a.issuer=? and a.subject=? and a.deleted_at is null and v.published_at is not null
				and exists (select 1 from jsonb_array_elements(v.definition->'blocks') as b
				where b->>'kind'='AGENT' and lower(b->>'resourceId')=?))
				""", actor.issuer(), actor.subject(), parseUuid(id).toString()).get(0, Boolean.class);
	}

	private static final String SUMMARY = """
			select a.id,v.definition->>'name' as name,v.definition->>'description' as description,
			    v.version,a.release_no,v.published_at,v.note
			""";

	private static final String CURRENT = ",a.creator_id,a.creator,a.create_time,a.updater_id,a.updater,a.update_time ";

	private static final String HISTORICAL = ",v.creator_id,v.creator,v.create_time ";

	private static final String SCOPE = """
			from ont_aip_logic a join ont_aip_logic_revision v on v.logic_id=a.id
			where a.issuer=? and a.subject=? and a.deleted_at is null
			""";

	private static final String OWNER = " where issuer=? and subject=? and id=? and deleted_at is null ";

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 业务数据库
	 * @param resourceAuditService 提交后的变更审计
	 */
	public JooqAiLogicRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "AI_LOGIC_UNAVAILABLE", "AI 函数存储暂不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 本人身份
	 * @param q AI 函数名称或说明的关键字
	 * @param page 页码
	 * @param size 每页数量
	 * @param publishedOnly 仅查询已发布的修订
	 * @return AI 函数目录，不读取指令和变量值
	 */
	public AccessPage<AiLogicSummaryDTO> list(AuthenticatedIdentity actor, String q, int page, int size,
			boolean publishedOnly) {
		var db = requireDslContext();
		String scope = SCOPE
				+ (publishedOnly ? " and v.version=a.release_no and v.published_at is not null "
						: " and v.version=a.version ")
				+ """
						and position(lower(?) in lower(concat_ws(' ',v.definition->>'name',v.definition->>'description')))>0
						""";
		String order = " order by a.update_time desc,a.id";
		long total = db.fetchSingle("select count(*) " + scope, actor.issuer(), actor.subject(), q).get(0, Long.class);
		var rows = db.fetch(SUMMARY + CURRENT + scope + order + " limit ? offset ?", actor.issuer(), actor.subject(), q,
				size, (page - 1L) * size);
		return new AccessPage<>(rows.map(row -> summary(row, false)), total);
	}

	/**
	 * @param actor 本人身份
	 * @param id AI 函数标识
	 * @param page 页码
	 * @param size 每页数量
	 * @param publishedOnly 仅查询已发布的修订
	 * @return 满足过滤条件的保存记录
	 */
	public AccessPage<AiLogicSummaryDTO> versions(AuthenticatedIdentity actor, String id, int page, int size,
			boolean publishedOnly) {
		var db = requireDslContext();
		var key = parseUuid(id);
		var head = db.fetchOne("select version from ont_aip_logic" + OWNER, actor.issuer(), actor.subject(), key);
		if (head == null)
			throw missing();
		String scope = SCOPE + " and a.id=?" + (publishedOnly ? " and v.published_at is not null" : "");
		long total = publishedOnly
				? db.fetchSingle("select count(*) " + scope, actor.issuer(), actor.subject(), key).get(0, Long.class)
				: head.get(0, Long.class);
		var rows = db.fetch(SUMMARY + HISTORICAL + scope + " order by v.version desc limit ? offset ?", actor.issuer(),
				actor.subject(), key, size, (page - 1L) * size);
		return new AccessPage<>(rows.map(row -> summary(row, true)), total);
	}

	/**
	 * @param actor 本人身份
	 * @param id AI 函数标识
	 * @param version 指定的保存版本；零读取最新工作稿或最新发布版
	 * @param published 是否要求存在发布事实
	 * @return 当前配置或指定修订，未发布的版本不能作为正式版调用
	 */
	public AiLogicDetailDTO detail(AuthenticatedIdentity actor, String id, long version, boolean published) {
		boolean historical = version > 0 || published;
		String latest = published ? "a.release_no" : "a.version";
		String sql = SUMMARY + (historical ? HISTORICAL : CURRENT) + ",v.definition::text as definition " + SCOPE
				+ " and a.id=? and v.version=case when ?=0 then " + latest + " else ? end"
				+ (published ? " and v.published_at is not null" : "");
		var row = requireDslContext().fetchOne(sql, actor.issuer(), actor.subject(), parseUuid(id), version, version);
		if (row == null)
			throw missing();
		return new AiLogicDetailDTO(summary(row, historical),
				JSON.readValue(row.get("definition", String.class), AiLogicDefinitionDTO.class));
	}

	/**
	 * @param actor 本人身份
	 * @param id AI 函数标识，新建时为空
	 * @param version 预期工作版本
	 * @param definition AI 函数快照
	 * @param note 保存说明
	 * @return AI 函数标识
	 */
	public String save(AuthenticatedIdentity actor, String id, long version, AiLogicDefinitionDTO definition,
			String note) {
		var db = requireDslContext();
		UUID key = id == null ? UUID.randomUUID() : parseUuid(id);
		String json = JSON.writeValueAsString(definition);
		if (json.contains("\\u0000") || note.indexOf(0) >= 0)
			throw new BusinessException(422, "AI_LOGIC_INVALID", "AI 函数配置不能包含空字符");
		int rows = id == null
				? db.execute("""
						insert into ont_aip_logic(id,issuer,subject,creator_id,creator,updater_id,updater)
						values(?,?,?,?,?,?,?)
						""", key, actor.issuer(), actor.subject(), actor.subject(), actor.recordName(), actor.subject(),
						actor.recordName())
				: db.execute("""
						update ont_aip_logic set version=version+1,updater_id=?,updater=?,update_time=now()
						""" + OWNER + " and version=?", actor.subject(), actor.recordName(), actor.issuer(),
						actor.subject(), key, version);
		changed(rows);
		db.execute("""
				insert into ont_aip_logic_revision(logic_id,version,definition,note,creator_id,creator)
				values(?,?,?::jsonb,?,?,?)
				""", key, version + 1, json, note, actor.subject(), actor.recordName());
		this.resourceAuditService.record(actor, "AIP_LOGIC", key.toString(), id == null ? "CREATE" : "UPDATE");
		return key.toString();
	}

	/**
	 * @param actor 发布人
	 * @param id AI 函数标识
	 * @param version 经过校验的最新工作版本
	 */
	public void publish(AuthenticatedIdentity actor, String id, long version) {
		var db = requireDslContext();
		UUID key = parseUuid(id);
		int published = db.execute("""
				update ont_aip_logic set release_no=version,updater_id=?,updater=?,update_time=now()
				""" + OWNER + " and version=? and release_no<version", actor.subject(), actor.recordName(),
				actor.issuer(), actor.subject(), key, version);
		changed(published);
		int revisions = db.execute("""
				update ont_aip_logic_revision set published_at=now(),publisher_id=?,publisher=?
				where logic_id=? and version=? and published_at is null
				""", actor.subject(), actor.recordName(), key, version);
		changed(revisions);
		this.resourceAuditService.record(actor, "AIP_LOGIC", id, "PUBLISH");
	}

	/**
	 * @param actor 本人身份
	 * @param id AI 函数标识
	 * @param version 预期工作版本
	 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		changed(requireDslContext().execute("""
				update ont_aip_logic set deleted_at=now(),updater_id=?,updater=?,update_time=now()
				""" + OWNER + " and version=?", actor.subject(), actor.recordName(), actor.issuer(), actor.subject(),
				parseUuid(id), version));
		this.resourceAuditService.record(actor, "AIP_LOGIC", id, "DELETE");
	}

	/**
	 * @param row 可见记录
	 * @param historical 是否按保存时审计展示
	 * @return 不含系统指令和工具定义的版本摘要
	 */
	private AiLogicSummaryDTO summary(Record row, boolean historical) {
		long version = row.get("version", Long.class);
		long release = row.get("release_no", Long.class);
		return new AiLogicSummaryDTO(row.get("id", String.class), row.get("name", String.class),
				row.get("description", String.class), version, release, row.get("note", String.class),
				row.get("published_at") != null, historical ? creationAudit(row) : recordAudit(row));
	}

	/**
	 * @param rows 应当恰好修改当前工作版本一次
	 */
	private void changed(int rows) {
		if (rows != 1) {
			LOG.warn("AI 函数写入时工作版本不再可用 affected={}", rows);
			throw new BusinessException(409, "AI_LOGIC_CONFLICT", "AI 函数版本或发布状态已改变，请刷新后重试");
		}
	}

	/**
	 * @return 不区分他人资源、缺失、删除及未发布版本
	 */
	private BusinessException missing() {
		return new BusinessException(404, "AI_LOGIC_MISSING", "AI 函数或指定的版本不存在或不可访问");
	}

}
