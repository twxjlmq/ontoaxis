package io.ontoaxis.object.repository.impl;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetSummaryDTO;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 集合头只维护归属和当前版本。更新追加不可变版本，移除后不再允许解析旧引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqSavedObjectSetRepository extends AbstractJooqRepository {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqSavedObjectSetRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	private static final String HEADER = "select s.id,s.type_id,v.name,v.description,v.kind,v.version,";

	private static final String CURRENT = HEADER
			+ "s.creator_id,s.creator,s.create_time,s.updater_id,s.updater,s.update_time";

	private static final String HISTORY = HEADER + "v.creator_id,v.creator,v.create_time";

	private static final String SCOPE = """
			 from ont_object_set s join ont_object_set_version v on v.set_id=s.id
			 where s.issuer=? and s.subject=? and s.deleted_at is null
			""";

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 业务数据库
	 * @param resourceAuditService 提交后审计
	 */
	public JooqSavedObjectSetRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "OBJECT_SET_UNAVAILABLE", "集合存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 当前主体
	 * @param typeId 已授权类型
	 * @param q 关键词
	 * @param page 页码
	 * @param size 每页条数
	 * @return 同一授权范围的条目和总量
	 */
	public AccessPage<ObjectSetSummaryDTO> list(AuthenticatedIdentity actor, String typeId, String q, int page,
			int size) {
		var db = requireDslContext();
		String scope = SCOPE
				+ " and v.version=s.version and s.type_id=? and position(lower(?) in lower(v.name||' '||v.description))>0";
		long total = db.fetchSingle("select count(*)" + scope, actor.issuer(), actor.subject(), parseUuid(typeId), q)
			.get(0, Long.class);
		var rows = db.fetch(CURRENT + scope + " order by s.update_time desc,s.id limit ? offset ?", actor.issuer(),
				actor.subject(), parseUuid(typeId), q, size, (page - 1L) * size);
		return new AccessPage<>(rows.map(row -> summary(row, false)), total);
	}

	/**
	 * @param actor 当前主体
	 * @param id 集合标识
	 * @param page 页码
	 * @param size 每页条数
	 * @return 版本摘要和创建记录
	 */
	public AccessPage<ObjectSetSummaryDTO> history(AuthenticatedIdentity actor, String id, int page, int size) {
		var db = requireDslContext();
		String scope = SCOPE + " and s.id=?";
		long total = db.fetchSingle("select count(*)" + scope, actor.issuer(), actor.subject(), parseUuid(id))
			.get(0, Long.class);
		var rows = db.fetch(HISTORY + scope + " order by v.version desc limit ? offset ?", actor.issuer(),
				actor.subject(), parseUuid(id), size, (page - 1L) * size);
		return new AccessPage<>(rows.map(row -> summary(row, true)), total);
	}

	/**
	 * @param actor 当前负责人
	 * @param id 集合标识
	 * @param version 固定版本，零读取当前版本
	 * @return 未展开的集合条件，调用方须按当前授权复核
	 */
	public SavedObjectSetDTO detail(AuthenticatedIdentity actor, String id, long version) {
		String select = version == 0 ? CURRENT : HISTORY;
		var row = requireDslContext().fetchOne(
				select + ",v.definition::text as definition" + SCOPE
						+ " and s.id=? and v.version=coalesce(nullif(?,0),s.version)",
				actor.issuer(), actor.subject(), parseUuid(id), version);
		if (row == null)
			throw new BusinessException(404, "OBJECT_SET_MISSING", "对象集合或版本不存在");
		var summary = summary(row, version != 0);
		String definition = row.get("definition", String.class);
		if ("STATIC".equals(summary.kind()))
			return new SavedObjectSetDTO(summary, null, Arrays.asList(JSON.readValue(definition, String[].class)));
		return new SavedObjectSetDTO(summary, JSON.readValue(definition, ObjectQueryDTO.class), List.of());
	}

	/**
	 * @param actor 集合负责人
	 * @param id 被引用的集合
	 */
	public void reserve(AuthenticatedIdentity actor, String id) {
		if (requireDslContext().fetchOne("""
				select id from ont_object_set where id=? and issuer=? and subject=? and deleted_at is null for update
				""", parseUuid(id), actor.issuer(), actor.subject()) == null)
			throw new BusinessException(404, "OBJECT_SET_MISSING", "对象集合不可用");
	}

	/**
	 * @param row 摘要记录
	 * @param history 是否读取历史版本
	 * @return 含对应版本审计的元数据
	 */
	private ObjectSetSummaryDTO summary(Record row, boolean history) {
		return new ObjectSetSummaryDTO(row.get("id", String.class), row.get("type_id", String.class),
				row.get("name", String.class), row.get("description", String.class), row.get("kind", String.class),
				row.get("version", Long.class), history ? creationAudit(row) : recordAudit(row));
	}

	/**
	 * @param actor 当前负责人
	 * @param value 已校验的集合
	 * @return 集合标识
	 */
	public String save(AuthenticatedIdentity actor, SavedObjectSetDTO value) {
		var meta = value.summary();
		var db = requireDslContext();
		boolean create = meta.id().isEmpty();
		UUID id = create ? UUID.randomUUID() : parseUuid(meta.id());
		if (create) {
			changed(db.execute("""
					insert into ont_object_set(id,issuer,subject,type_id,creator_id,creator,updater_id,updater)
					values(?,?,?,?,?,?,?,?)
					""", id, actor.issuer(), actor.subject(), parseUuid(meta.typeId()), actor.subject(),
					actor.recordName(), actor.subject(), actor.recordName()));
		}
		else {
			changed(db.execute("""
					update ont_object_set set version=version+1,updater_id=?,updater=?,update_time=now()
					where id=? and issuer=? and subject=? and type_id=? and version=? and deleted_at is null
					""", actor.subject(), actor.recordName(), id, actor.issuer(), actor.subject(),
					parseUuid(meta.typeId()), meta.version()));
		}
		String definition = JSON.writeValueAsString("STATIC".equals(meta.kind()) ? value.ids() : value.query());
		changed(db.execute("""
				insert into ont_object_set_version(set_id,version,name,description,kind,definition,creator_id,creator)
				values(?,?,?,?,?,?::jsonb,?,?)
				""", id, meta.version() + 1, meta.name(), meta.description(), meta.kind(), definition, actor.subject(),
				actor.recordName()));
		this.resourceAuditService.record(actor, "OBJECT_SET", id.toString(), create ? "CREATE" : "UPDATE");
		return id.toString();
	}

	/**
	 * @param actor 当前主体
	 * @param id 集合标识
	 * @param version 预期版本
	 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		changed(requireDslContext().execute("""
				update ont_object_set set deleted_at=now(),updater_id=?,updater=?,update_time=now()
				where issuer=? and subject=? and id=? and version=? and deleted_at is null
				""", actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), parseUuid(id), version));
		this.resourceAuditService.record(actor, "OBJECT_SET", id, "DELETE");
	}

	/**
	 * @param count 预期恰好一行
	 */
	private void changed(int count) {
		if (count != 1) {
			LOG.warn("对象集合版本冲突 affected={}", count);
			throw new BusinessException(409, "OBJECT_SET_CONFLICT", "集合已修改或不可用，请刷新后重试");
		}
	}

}
