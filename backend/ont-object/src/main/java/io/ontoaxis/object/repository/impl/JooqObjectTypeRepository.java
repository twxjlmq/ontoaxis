package io.ontoaxis.object.repository.impl;

import io.ontoaxis.object.security.ObjectApplicationScope;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.dto.ObjectTypeVersionDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.RowCountQuery;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 对象类型目录、追加式发布版本与生效引用。仅持有本模块元数据，通过调用方事务保证指针和引用一致。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqObjectTypeRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String TYPE_FIELDS = """
			select id, code, coalesce(nullif(trim(definition->>'pluralName'),''), definition->>'name') as name,
			       definition->>'description' as description,
			       owner_name, version, update_time, definition->>'status' as status,
			       definition->>'visibility' as visibility,definition->>'icon' as icon,definition->>'color' as color,
			       exists(select 1 from ont_object_sync_run s where s.type_id=ont_object_type.id
			           and s.status='RUNNING' and not s.preview) as syncing,
			         creator_id,creator,create_time,updater_id,updater
			from ont_object_type
			where issuer=? and deleted_at is null
			""";

	private static final String SUMMARY = TYPE_FIELDS + " and subject=? ";

	private static final String FILTER = """
			and (?='' or definition->>'status'=?)
			and (?='' or definition->>'visibility'=?)
			and position(lower(?) in
			  lower(code || ' ' || coalesce(definition->>'pluralName','') || ' ' || (definition->>'name') || ' ' || (definition->>'description'))) > 0
			""";

	private static final String REACHABLE = """
			with recursive reachable(id) as (
			  select value::uuid from jsonb_array_elements_text(cast(? as jsonb))
			  union select r.target_id from reachable a join ont_object_type_reference r on r.type_id=a.id
			)
			""";

	private final ResourceAuditService audit;

	/** 无数据库时仍能生成 API 文档，真实访问必须具备业务数据源。 */
	public JooqObjectTypeRepository(Optional<DSLContext> dslContext, ResourceAuditService audit) {
		super(dslContext, () -> new BusinessException(503, "OBJECT_TYPE_UNAVAILABLE", "对象类型存储不可用"));
		this.audit = audit;
	}

	/** 负责人范围同时用于总数和分页。 */
	public AccessPage<ObjectTypeSummaryDTO> search(AuthenticatedIdentity actor, String query, String status,
			String visibility, int page, int size) {
		DSLContext db = requireDslContext();
		long total = db
			.fetchSingle("select count(*) from ont_object_type where issuer=? and subject=? and deleted_at is null "
					+ FILTER, actor.issuer(), actor.subject(), status, status, visibility, visibility, query)
			.get(0, Long.class);
		List<ObjectTypeSummaryDTO> items = db
			.fetch(SUMMARY + FILTER + " order by update_time desc,id limit ? offset ?", actor.issuer(), actor.subject(),
					status, status, visibility, visibility, query, size, (page - 1) * size)
			.map(this::summary);
		return new AccessPage<>(items, total);
	}

	/** 浏览器在计数与分页前排除隐藏类型，并优先列出突出显示的类型。 */
	public AccessPage<ObjectTypeSummaryDTO> explore(AuthenticatedIdentity actor, String keyword, int page, int size,
			Set<String> shared) {
		DSLContext db = requireDslContext();
		var owner = ObjectApplicationScope.current() == null ? actor.subject() : null;
		var granted = shared.stream().map(this::parseUuid).toArray(UUID[]::new);
		String visible = TYPE_FIELDS
				+ """
						            and (id=any(?::uuid[]) or (subject=? and not exists (
						                select 1 from ont_object_security s where s.type_id=ont_object_type.id and s.enabled)))
						and definition->>'visibility' <> 'HIDDEN'
						and position(lower(?) in lower(code || ' ' || coalesce(definition->>'pluralName','') || ' ' || (definition->>'name'))) > 0
						""";
		long total = db
			.fetchSingle("select count(*) from (" + visible + ") visible_types", actor.issuer(), granted, owner,
					keyword)
			.get(0, Long.class);
		var items = db.fetch(visible + """
				order by (definition->>'visibility'='PROMINENT') desc, name, id limit ? offset ?
				""", actor.issuer(), granted, owner, keyword, size, (page - 1) * size).map(this::summary);
		return new AccessPage<>(items, total);
	}

	/** 未找到或负责人不匹配时统一拒绝。 */
	public ObjectTypeSummaryDTO loadTypeSummary(AuthenticatedIdentity actor, String id) {
		return summary(
				requireDslContext().fetchOne(SUMMARY + " and id=?", actor.issuer(), actor.subject(), parseUuid(id)));
	}

	/** 仅用于已通过类型实例授权的查询，定义管理始终按负责人独立校验。 */
	public ObjectTypeSummaryDTO authorizedType(AuthenticatedIdentity actor, String id) {
		return summary(requireDslContext().fetchOne(TYPE_FIELDS + " and id=?", actor.issuer(), parseUuid(id)));
	}

	private ObjectTypeSummaryDTO summary(Record row) {
		if (row == null)
			throw missing();
		return new ObjectTypeSummaryDTO(row.get("id", String.class), row.get("code", String.class),
				row.get("name", String.class), row.get("description", String.class),
				row.get("owner_name", String.class), row.get("version", Long.class), row.get("version", Long.class),
				row.get("status", String.class), row.get("visibility", String.class), row.get("icon", String.class),
				row.get("color", String.class), recordAudit(row),
				Boolean.TRUE.equals(row.get("syncing", Boolean.class)));
	}

	/** 零读取当前版本，正数只读取指定快照。 */
	public ObjectTypeDefinitionDTO definition(ObjectTypeSummaryDTO type, long release) {
		UUID id = parseUuid(type.id());
		DSLContext db = requireDslContext();
		Record row = release == 0
				? db.fetchOne("select definition::text from ont_object_type where id=? and version=?", id,
						type.version())
				: db.fetchOne("select definition::text from ont_object_type_release where type_id=? and release_no=?",
						id, release);
		if (row == null)
			throw missing();
		return JSON.readValue(row.get(0, String.class), ObjectTypeDefinitionDTO.class);
	}

	/** 最近一百个版本，历史详情允许按已知版本号单独读取。 */
	public List<ObjectTypeVersionDTO> versions(ObjectTypeSummaryDTO type) {
		return requireDslContext()
			.fetch("""
					select release_no,published_at,definition->>'datasetId',definition->>'revision',creator_id,creator,create_time
					from ont_object_type_release where type_id=? order by release_no desc limit 100
					""",
					parseUuid(type.id()))
			.map(row -> new ObjectTypeVersionDTO(row.get(0, Long.class), row.get(1, OffsetDateTime.class).toInstant(),
					row.get(2, String.class), row.get(3, Long.class), creationAudit(row)));
	}

	/** 仅展示生效版本的入边。自引用随类型一起删除。 */
	public List<String> references(AuthenticatedIdentity actor, String id) {
		DSLContext db = requireDslContext();
		List<String> references = new ArrayList<>();
		if (db.fetchSingle("""
				select exists(select 1 from ont_object_instance where type_id=?)
				    or exists(select 1 from ont_object_sync_run where type_id=? and status='RUNNING')
				""", parseUuid(id), parseUuid(id)).get(0, Boolean.class))
			references.add("对象实例或正在执行的同步");
		if (db.fetchSingle("""
				select exists(select 1 from ont_object_set where type_id=? and issuer=? and deleted_at is null)
				""", parseUuid(id), actor.issuer()).get(0, Boolean.class))
			references.add("已保存的对象集合");
		references.addAll(db.fetch("""
				select code,version from ont_action_type where issuer=? and subject=? and deleted_at is null
				and type_id=? order by code limit 100
				""", actor.issuer(), actor.subject(), parseUuid(id))
			.map(row -> "动作类型 " + row.get(0, String.class) + " · V" + row.get(1, Long.class)));
		references.addAll(db.fetch("""
				select code,version from ont_link_type where issuer=? and subject=? and deleted_at is null
				and (source_type_id=? or target_type_id=?) order by code limit 100
				""", actor.issuer(), actor.subject(), parseUuid(id), parseUuid(id))
			.map(row -> "关联类型 " + row.get(0, String.class) + " · V" + row.get(1, Long.class)));
		references.addAll(db.fetch("""
				select t.code, r.property_code, r.release_no from ont_object_type_reference r
				join ont_object_type t on t.id=r.type_id
				where r.target_id=? and t.id<>r.target_id and t.issuer=? and t.subject=?
				order by t.code,r.property_code limit 100
				""", parseUuid(id), actor.issuer(), actor.subject())
			.map(r -> r.get(0, String.class) + "."
					+ ("$replacement".equals(r.get(1, String.class)) ? "替代类型" : r.get(1, String.class)) + " · V"
					+ r.get(2, Long.class)));
		return List.copyOf(references);
	}

	/** 曾经离开实验阶段的类型不能借状态切换重写主键。被其他类型引用时也须保持兼容。 */
	public boolean needsStableContract(String id) {
		UUID key = parseUuid(id);
		return requireDslContext()
			.fetchSingle(
					"""
							select exists(select 1 from ont_object_type_release where type_id=? and definition->>'status'<>'EXPERIMENTAL')
							    or exists(select 1 from ont_object_type_reference where target_id=? and type_id<>target_id)
							    or exists(select 1 from ont_object_instance where type_id=?)
							    or exists(select 1 from ont_action_type where type_id=? and deleted_at is null)
							    or exists(select 1 from ont_link_type where (source_type_id=? or target_type_id=?) and deleted_at is null)
							""",
					key, key, key, key, key, key)
			.get(0, Boolean.class);
	}

	/** 目标检查与删除共用行锁。按标识一次有序锁定当前类型及全部引用目标，避免交叉发布锁顺序反转。 */
	public void checkTargets(AuthenticatedIdentity actor, String id, ObjectTypeDefinitionDTO definition, boolean lock) {
		Set<UUID> targets = new HashSet<>();
		for (ObjectPropertyDTO property : definition.properties()) {
			if ("REFERENCE".equals(property.type())) {
				if (property.referenceTypeId().isBlank())
					throw invalidTarget();
				targets.add(parseUuid(property.referenceTypeId()));
			}
		}
		UUID source = id == null ? null : parseUuid(id);
		if (!definition.replacementId().isBlank()) {
			UUID replacement = parseUuid(definition.replacementId());
			if (replacement.equals(source))
				throw invalidTarget();
			targets.add(replacement);
		}
		if (source != null) {
			targets.remove(source);
			lockReachable(actor, source, targets);
			return;
		}
		if (targets.isEmpty())
			return;
		String query = """
				select id from ont_object_type where issuer=? and subject=? and deleted_at is null
				and id in (select value::uuid from jsonb_array_elements_text(cast(? as jsonb)))
				order by id
				""";
		Result<Record> rows = requireDslContext().fetch(lock ? query + " for update" : query, actor.issuer(),
				actor.subject(), JSON.writeValueAsString(targets));
		if (rows.size() != targets.size())
			throw invalidTarget();
	}

	/** 并发新增的两条边可能通过多跳路径相连。锁定各自可达的类型，等待锁后用新快照复查路径。 */
	private void lockReachable(AuthenticatedIdentity actor, UUID source, Set<UUID> targets) {
		DSLContext db = requireDslContext();
		String roots = JSON.writeValueAsString(targets);
		Set<UUID> locked = db.fetch(REACHABLE + """
				select t.id from ont_object_type t
				where t.issuer=? and t.subject=? and t.deleted_at is null
				  and (t.id=? or t.id in (select id from reachable))
				order by t.id for update of t
				""", roots, actor.issuer(), actor.subject(), source).intoSet(0, UUID.class);
		if (!locked.contains(source) || !locked.containsAll(targets))
			throw invalidTarget();
		if (targets.isEmpty())
			return;
		Set<UUID> reachable = db.fetch(REACHABLE + "select id from reachable", roots).intoSet(0, UUID.class);
		if (reachable.contains(source))
			throw new BusinessException(409, "CYCLIC_TYPE_REFERENCE", "当前引用会形成对象类型循环");
		// 等锁时若出现新路径，继续追加行锁会破坏统一的加锁顺序。
		if (!locked.containsAll(reachable))
			throw new BusinessException(409, "STALE_TYPE_REFERENCE", "对象类型引用已变更，请刷新后重试");
	}

	/** 仅防止个人集合建引用时发生删除或撤权。调用者在锁内按最新策略验证查询和成员，不授予类型管理权限。 */
	public void lockForSet(AuthenticatedIdentity actor, String id) {
		if (requireDslContext().fetchOne("""
				select id from ont_object_type where issuer=? and id=? and deleted_at is null for share
				""", actor.issuer(), parseUuid(id)) == null)
			throw missing();
	}

	/** 锁定类型并返回当前状态，防止删除检查期间状态或引用变更。 */
	public String lockStatus(AuthenticatedIdentity actor, String id) {
		Record row = requireDslContext().fetchOne("""
				select definition->>'status' as status from ont_object_type
				where issuer=? and subject=? and id=? and deleted_at is null for update
				""", actor.issuer(), actor.subject(), parseUuid(id));
		if (row == null)
			throw missing();
		return row.get("status", String.class);
	}

	/** 新建或按预期版本替换当前定义，同一事务追加不可变快照。 */
	public void write(AuthenticatedIdentity actor, String id, long version, ObjectTypeDefinitionDTO value,
			String schema) {
		UUID key = parseUuid(id);
		DSLContext db = requireDslContext();
		String definition = JSON.writeValueAsString(value);
		if (version == 0) {
			String owner = actor.recordName();
			int count = db.execute(
					"""
							insert into ont_object_type(id,issuer,subject,owner_name,code,definition,creator_id,creator,updater_id,updater)
							values(?,?,?,?,?,cast(? as jsonb),?,?,?,?) on conflict do nothing
							""",
					key, actor.issuer(), actor.subject(), owner == null ? "负责人" : owner, value.code(), definition,
					actor.subject(), actor.recordName(), actor.subject(), actor.recordName());
			if (count == 0)
				throw duplicate();
		}
		else {
			try {
				changed(db.execute(
						"""
								update ont_object_type set code=?,definition=cast(? as jsonb),version=version+1,update_time=now(),
								  updater_id=?,updater=?
								where issuer=? and subject=? and id=? and version=? and deleted_at is null
								""",
						value.code(), definition, actor.subject(), actor.recordName(), actor.issuer(), actor.subject(),
						key, version));
			}
			catch (org.springframework.dao.DuplicateKeyException collision) {
				throw new BusinessException(409, "DUPLICATE_TYPE", "对象类型 API 名称已存在", collision);
			}
		}
		changed(db.execute("""
				insert into ont_object_type_release(type_id,release_no,definition,schema_json,creator_id,creator)
				values(?,?,cast(? as jsonb),cast(? as jsonb),?,?)
				""", key, version + 1, definition, schema, actor.subject(), actor.recordName()));
		this.audit.record(actor, "OBJECT_TYPE", id, version == 0 ? "CREATE" : "UPDATE");
	}

	/** 删除保留历史，当前目录、入口及编码唯一性只考虑仍然可用的类型。 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		changed(requireDslContext().execute("""
				update ont_object_type set deleted_at=now(),update_time=now(),updater_id=?,updater=?
				where issuer=? and subject=? and id=? and version=? and deleted_at is null
				""", actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), parseUuid(id), version));
		this.audit.record(actor, "OBJECT_TYPE", id, "DELETE");
		clearReferences(id);
	}

	/** 只清除该类型声明的出边。 */
	private void clearReferences(String id) {
		requireDslContext().execute("delete from ont_object_type_reference where type_id=?", parseUuid(id));
	}

	/** 替换当前出边，原始映射仍可从历史版本读取。 */
	public void replaceReferences(AuthenticatedIdentity actor, String id, long release, ObjectTypeDefinitionDTO value) {
		UUID key = parseUuid(id);
		DSLContext db = requireDslContext();
		clearReferences(id);
		List<RowCountQuery> inserts = new ArrayList<>();
		for (ObjectPropertyDTO property : value.properties()) {
			if ("REFERENCE".equals(property.type())) {
				inserts.add(reference(actor, key, release, property.code(), property.referenceTypeId()));
			}
		}
		if (!value.replacementId().isBlank())
			inserts.add(reference(actor, key, release, "$replacement", value.replacementId()));
		if (!inserts.isEmpty())
			db.batch(inserts).execute();
	}

	private RowCountQuery reference(AuthenticatedIdentity actor, UUID key, long release, String code, String target) {
		return requireDslContext().query("""
				insert into ont_object_type_reference(type_id,release_no,property_code,target_id,creator_id,creator)
				values(?,?,?,?,?,?)
				""", key, release, code, parseUuid(target), actor.subject(), actor.recordName());
	}

	private void changed(int count) {
		if (count != 1)
			throw new BusinessException(409, "STALE_OBJECT_TYPE", "对象类型已变更，请刷新后重试");
	}

	private BusinessException duplicate() {
		return new BusinessException(409, "DUPLICATE_TYPE", "对象类型 API 名称已存在");
	}

	private BusinessException missing() {
		return new BusinessException(404, "OBJECT_TYPE_MISSING", "对象类型或版本不存在");
	}

	private BusinessException invalidTarget() {
		return new BusinessException(422, "INVALID_REFERENCE", "引用目标必须为本人负责的有效类型，替代类型不能是自身");
	}

}
