package io.ontoaxis.object.repository.impl;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionTypeDTO;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 使用 jOOQ 维护动作的动态 JSONB 规则、关联引用和发布快照，命令与模型共用 PG 行锁。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqActionTypeRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String SCOPE = """
			from ont_action_type a join ont_object_type t on a.type_id=t.id
			where a.issuer=? and a.subject=? and a.deleted_at is null
			and t.issuer=a.issuer and t.subject=a.subject and t.deleted_at is null
			""";

	private static final String COLUMNS = """
			select a.id,a.version,a.definition::text as definition,
			    coalesce(nullif(trim(t.definition->>'pluralName'),''),t.definition->>'name') as type_name,
			    a.creator_id,a.creator,a.create_time,a.updater_id,a.updater,a.update_time
			""";

	private static final String SELECT = COLUMNS + SCOPE;

	// 目录只携带本次请求的操作及字段集合，策略表控制是否仍允许沿用原负责人权限。
	private static final String AVAILABLE = """
			from ont_action_type a
			join ont_object_type t on t.id=a.type_id and t.issuer=a.issuer and t.subject=a.subject
			left join ont_link_type l on l.id=a.link_type_id and l.source_type_id=t.id
			    and l.issuer=a.issuer and l.subject=a.subject and l.deleted_at is null
			left join ont_object_type b on b.id=l.target_type_id and b.issuer=a.issuer and b.subject=a.subject
			    and b.deleted_at is null and b.definition->>'visibility'<>'HIDDEN'
			left join ont_object_security s on s.type_id=t.id and s.enabled
			left join ont_object_security z on z.type_id=b.id and z.enabled
			cross join (select ?::jsonb as grants,?::text as actor) viewer
			cross join lateral (select viewer.grants->(t.id::text) as src,viewer.grants->(b.id::text) as dst,
			    a.definition->>'effect' as op,a.definition->>'conditionField' as cond) perm
			where a.issuer=? and a.deleted_at is null and a.definition->>'status'='ACTIVE'
			and t.deleted_at is null and t.definition->>'visibility'<>'HIDDEN'
			and ((s.type_id is null and a.subject=viewer.actor)
			  or (s.type_id is not null and jsonb_exists(perm.src,perm.op)
			    and (perm.cond='' or jsonb_exists(perm.src->'searchable',perm.cond))
			    and jsonb_exists_all(perm.src->perm.op,array(
			        select jsonb_array_elements_text(a.definition->'parameters')
			        union all select jsonb_object_keys(a.definition->'defaults')
			        union all select p->>'code' from jsonb_array_elements(t.definition->'properties') p
			            where perm.op='CREATE' and p->>'defaultValue'<>''
			    ))))
			and ((a.link_type_id is null and perm.op in ('CREATE','EDIT','DELETE'))
			  or (perm.op in ('LINK','UNLINK') and b.id is not null
			    and ((z.type_id is null and a.subject=viewer.actor)
			         or (z.type_id is not null and jsonb_exists(perm.dst,perm.op)))
			    and (l.definition->>'mode'<>'FOREIGN_KEY' or
			        case when l.definition->>'cardinality'='ONE_TO_MANY' then
			            (z.type_id is null or jsonb_exists(perm.dst->perm.op,l.definition->>'targetField'))
			            and (s.type_id is null or jsonb_exists(perm.src->'searchable',l.definition->>'sourceField'))
			        else
			            (s.type_id is null or jsonb_exists(perm.src->perm.op,l.definition->>'sourceField'))
			            and (z.type_id is null or jsonb_exists(perm.dst->'searchable',l.definition->>'targetField'))
			        end)))
			""";

	private static final String AVAILABLE_COLUMNS = COLUMNS + """
			,b.id as target_id,l.definition->>'forwardName' as forward_name,
			(s.type_id is not null or z.type_id is not null) as protected_action
			""";

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 事务绑定的 PG 上下文
	 * @param resourceAuditService 辅助操作审计入口
	 */
	public JooqActionTypeRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "ACTION_UNAVAILABLE", "动作存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 负责人
	 * @param query API 名称或显示名称关键字
	 * @param typeId 限定作用对象类型，空串不限
	 * @param page 页码
	 * @param size 每页条数
	 * @return 同一范围的动作类型与总数
	 */
	public AccessPage<ActionTypeDTO> list(AuthenticatedIdentity actor, String query, String typeId, int page,
			int size) {
		var db = requireDslContext();
		UUID type = typeId.isBlank() ? null : parseUuid(typeId);
		String filter = """
				and (?::uuid is null or a.type_id=?)
				and position(lower(?) in lower(concat_ws(' ',a.code,a.definition->>'name',t.definition->>'pluralName',t.definition->>'name')))>0
				""";
		var count = db
			.fetchSingle("select count(*) " + SCOPE + filter, actor.issuer(), actor.subject(), type, type, query)
			.get(0, Long.class);
		var rows = db.fetch(SELECT + filter + " order by a.update_time desc,a.id limit ? offset ?", actor.issuer(),
				actor.subject(), type, type, query, size, (page - 1) * size);
		return new AccessPage<>(rows.map(row -> mapActionType(row, false)), count);
	}

	/**
	 * @param actor 负责人
	 * @param id 动作标识
	 * @param lock 变更定义与执行时持有同一动作的锁
	 * @return 生效定义
	 */
	public ActionTypeDTO loadActionType(AuthenticatedIdentity actor, String id, boolean lock) {
		return mapActionType(requireDslContext().fetchOne(SELECT + " and a.id=?" + (lock ? " for update of a" : ""),
				actor.issuer(), actor.subject(), parseUuid(id)), false);
	}

	/**
	 * @param actor 负责人
	 * @param id 动作标识
	 * @param version 不可变发布版本
	 * @return 历史定义
	 */
	public ActionTypeDTO historical(AuthenticatedIdentity actor, String id, long version) {
		return mapActionType(requireDslContext().fetchOne("""
				select a.id,h.release_no as version,h.definition::text as definition,
				    coalesce(nullif(trim(t.definition->>'pluralName'),''),t.definition->>'name') as type_name,
				    h.creator_id,h.creator,h.create_time
				from ont_action_type a join ont_action_type_release h on h.action_id=a.id
				join ont_object_type t on t.id=(h.definition->>'typeId')::uuid
				where a.issuer=? and a.subject=? and a.id=? and a.deleted_at is null and h.release_no=?
				""", actor.issuer(), actor.subject(), parseUuid(id), version), true);
	}

	/**
	 * 当前定义和不可变快照必须在同一事务中写入。
	 * @param actor 负责人
	 * @param id 动作标识
	 * @param version 写入前的版本，零表示新增
	 * @param value 已核验的规则
	 */
	public void write(AuthenticatedIdentity actor, String id, long version, ActionDefinitionDTO value) {
		var db = requireDslContext();
		var key = parseUuid(id);
		var type = parseUuid(value.typeId());
		var link = value.linkTypeId().isEmpty() ? null : parseUuid(value.linkTypeId());
		var json = JSON.writeValueAsString(value);
		int affected;
		try {
			affected = version == 0
					? db.execute(
							"""
									insert into ont_action_type(id,issuer,subject,code,type_id,link_type_id,definition,version,creator_id,creator,updater_id,updater)
									values(?,?,?,?,?,?,?::jsonb,1,?,?,?,?)
									""",
							key, actor.issuer(), actor.subject(), value.code(), type, link, json, actor.subject(),
							actor.recordName(), actor.subject(), actor.recordName())
					: db.execute(
							"""
									update ont_action_type set code=?,type_id=?,link_type_id=?,definition=?::jsonb,version=version+1,
									    updater_id=?,updater=?,update_time=now()
									where id=? and issuer=? and subject=? and version=? and deleted_at is null
									""",
							value.code(), type, link, json, actor.subject(), actor.recordName(), key, actor.issuer(),
							actor.subject(), version);
		}
		catch (DuplicateKeyException ex) {
			throw new BusinessException(409, "DUPLICATE_ACTION", "动作 API 名称已存在", ex);
		}
		if (affected != 1)
			throw new BusinessException(409, "ACTION_CONFLICT", "动作版本已变更，请刷新重试");
		db.execute(
				"insert into ont_action_type_release(action_id,release_no,definition,creator_id,creator) values(?,?,?::jsonb,?,?)",
				key, version + 1, json, actor.subject(), actor.recordName());
		resourceAuditService.record(actor, "ACTION_TYPE", id, version == 0 ? "CREATE" : "UPDATE");
	}

	/**
	 * 已删除定义保留历史执行凭证。
	 * @param actor 负责人
	 * @param id 动作标识
	 * @param version 当前版本
	 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		if (requireDslContext().execute(
				"""
						update ont_action_type set deleted_at=now(),updater_id=?,updater=?,update_time=now()
						where id=? and issuer=? and subject=? and version=? and deleted_at is null
						and not exists(select 1 from ont_action_run r where r.action_id=ont_action_type.id and r.status='PENDING')
						""",
				actor.subject(), actor.recordName(), parseUuid(id), actor.issuer(), actor.subject(), version) != 1)
			throw new BusinessException(409, "ACTION_IN_USE", "动作正在审批或版本已变更");
		resourceAuditService.record(actor, "ACTION_TYPE", id, "DELETE");
	}

	private ActionTypeDTO mapActionType(Record row, boolean historical) {
		if (row == null)
			throw new BusinessException(404, "ACTION_MISSING", "动作类型不存在或不可访问");
		return new ActionTypeDTO(row.get("id", String.class), row.get("version", Long.class),
				row.get("type_name", String.class),
				JSON.readValue(row.get("definition", String.class), ActionDefinitionDTO.class),
				historical ? creationAudit(row) : recordAudit(row));
	}

	/**
	 * 读取内部执行定义。调用方须在使用参数、提交条件或审批人之前复核完整操作及行权限。
	 * @param actor 动作发起人
	 * @param id 当前动作标识
	 * @param lock 是否与动作维护串行
	 * @return 未裁剪的当前定义，仅供动作执行层使用
	 */
	public ActionTypeDTO execution(AuthenticatedIdentity actor, String id, boolean lock) {
		return mapActionType(requireDslContext().fetchOne(COLUMNS + """
				from ont_action_type a join ont_object_type t on a.type_id=t.id
				where a.issuer=? and a.id=? and a.deleted_at is null
				and t.issuer=a.issuer and t.subject=a.subject and t.deleted_at is null
				and (a.subject=? or exists(select 1 from ont_object_security s where s.type_id=t.id and s.enabled))
				""" + (lock ? " for update of a" : ""), actor.issuer(), parseUuid(id), actor.subject()), false);
	}

	/** 按操作合并同一类型下具备相应写权限的字段，行级交集留待实际请求校验。 */
	private String grants(Map<String, ObjectSecurityPlanDTO> plans) {
		Map<String, Map<String, Set<String>>> types = new HashMap<>();
		plans.forEach((id, plan) -> {
			Map<String, Set<String>> fields = new HashMap<>();
			fields.put("searchable", plan.searchable());
			for (var rule : plan.rules())
				for (var operation : rule.operations())
					fields.computeIfAbsent(operation, key -> new HashSet<>()).addAll(rule.editable());
			types.put(id, fields);
		});
		return JSON.writeValueAsString(types);
	}

	/** 已启用动作在总数和分页前按两端授权及实际写入字段过滤。 */
	public AccessPage<ActionTypeDTO> available(AuthenticatedIdentity actor, Map<String, ObjectSecurityPlanDTO> plans,
			String query, String typeId, int page, int size) {
		var db = requireDslContext();
		String permissions = grants(plans);
		UUID type = typeId.isBlank() ? null : parseUuid(typeId);
		String scope = AVAILABLE
				+ """
						and (?::uuid is null or a.type_id=?)
						and position(lower(?) in lower(concat_ws(' ',a.code,a.definition->>'name',t.definition->>'pluralName',t.definition->>'name')))>0
						""";
		long total = db
			.fetchSingle("select count(*) " + scope, permissions, actor.subject(), actor.issuer(), type, type, query)
			.get(0, Long.class);
		var rows = db.fetch(AVAILABLE_COLUMNS + scope + " order by a.id limit ? offset ?", permissions, actor.subject(),
				actor.issuer(), type, type, query, size, (page - 1L) * size);
		return new AccessPage<>(rows.map(this::callable), total);
	}

	/** 仅允许本次可用目录中的当前版本，身份或版本不匹配均按不可见处理。 */
	public ActionTypeDTO availableDetail(AuthenticatedIdentity actor, Map<String, ObjectSecurityPlanDTO> plans,
			String id, long release) {
		var row = requireDslContext().fetchOne(AVAILABLE_COLUMNS + AVAILABLE + " and a.id=? and (?=0 or a.version=?)",
				grants(plans), actor.subject(), actor.issuer(), parseUuid(id), release, release);
		return callable(row);
	}

	private ActionTypeDTO callable(Record row) {
		var action = mapActionType(row, false);
		var definition = action.definition();
		boolean restricted = row.get("protected_action", Boolean.class);
		if (restricted)
			definition = new ActionDefinitionDTO(definition.code(), definition.name(), "", definition.status(),
					definition.typeId(), definition.effect(), definition.linkTypeId(), definition.parameters(),
					definition.required(), Map.of(), "", "",
					definition.reviewer().isBlank() ? "" : "approval-required");
		return new ActionTypeDTO(action.id(), action.version(), action.typeName(), definition,
				restricted ? new RecordAuditDTO(null, null, null) : action.audit(), row.get("target_id", String.class),
				row.get("forward_name", String.class));
	}

}
