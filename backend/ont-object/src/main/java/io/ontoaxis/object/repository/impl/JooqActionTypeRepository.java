package io.ontoaxis.object.repository.impl;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionTypeDTO;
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

	private static final String SELECT = """
			select a.id,a.version,a.definition::text as definition,t.definition->>'name' as type_name,
			    a.creator_id,a.creator,a.create_time,a.updater_id,a.updater,a.update_time
			""" + SCOPE;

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
				and position(lower(?) in lower(concat_ws(' ',a.code,a.definition->>'name',t.definition->>'name')))>0
				""";
		var count = db
			.fetchSingle("select count(*) " + SCOPE + filter, actor.issuer(), actor.subject(), type, type, query)
			.get(0, Long.class);
		var rows = db.fetch(SELECT + filter + " order by a.update_time desc,a.id limit ? offset ?", actor.issuer(),
				actor.subject(), type, type, query, size, (page - 1) * size);
		return new AccessPage<>(rows.map(row -> map(row, false)), count);
	}

	/**
	 * @param actor 负责人
	 * @param id 动作标识
	 * @param lock 变更定义与执行时持有同一动作的锁
	 * @return 生效定义
	 */
	public ActionTypeDTO get(AuthenticatedIdentity actor, String id, boolean lock) {
		return map(requireDslContext().fetchOne(SELECT + " and a.id=?" + (lock ? " for update of a" : ""),
				actor.issuer(), actor.subject(), parseUuid(id)), false);
	}

	/**
	 * @param actor 负责人
	 * @param id 动作标识
	 * @param version 不可变发布版本
	 * @return 历史定义
	 */
	public ActionTypeDTO historical(AuthenticatedIdentity actor, String id, long version) {
		return map(requireDslContext().fetchOne("""
				select a.id,h.release_no as version,h.definition::text as definition,t.definition->>'name' as type_name,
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

	private ActionTypeDTO map(Record row, boolean historical) {
		if (row == null)
			throw new BusinessException(404, "ACTION_MISSING", "动作类型不存在或不可访问");
		return new ActionTypeDTO(row.get("id", String.class), row.get("version", Long.class),
				row.get("type_name", String.class),
				JSON.readValue(row.get("definition", String.class), ActionDefinitionDTO.class),
				historical ? creationAudit(row) : recordAudit(row));
	}

}
