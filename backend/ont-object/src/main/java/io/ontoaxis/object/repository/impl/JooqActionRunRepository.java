package io.ontoaxis.object.repository.impl;

import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 动作幂等凭证与执行历史。请求原文仅在服务器端比对或经审批恢复，不能由历史 API 取回。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqActionRunRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String SCOPE = """
			from ont_action_run r join ont_object_type t on t.id=r.type_id
			left join ont_action_type_release h on h.action_id=r.action_id and h.release_no=r.release_no
			left join ont_link_type l on l.id=nullif(h.definition->>'linkTypeId','')::uuid
			left join ont_object_type b on b.id=l.target_type_id
			where r.issuer=? and r.subject=? and t.issuer=r.issuer
			""";

	// 对象类型发生变化后不再输出旧属性快照，防止历史详情旁路隐藏字段。
	private static final String SELECT = """
			select r.id,r.action_id,r.name,r.release_no,r.status,r.message,
			    case when r.result->'before'='{}'::jsonb and r.result->'after'='{}'::jsonb then r.result::text
			                 when t.subject=r.subject and t.version=r.type_version and t.deleted_at is null and t.definition->>'visibility'<>'HIDDEN'
			        and l.version is not distinct from r.link_release and b.version is not distinct from r.target_version
			        and (b.id is null or (b.deleted_at is null and b.definition->>'visibility'<>'HIDDEN'))
			        and not exists(select 1 from ont_object_security p where p.enabled and p.type_id in (t.id,b.id))
			        then r.result::text end as result,
			    r.creator_id,r.creator,r.create_time,r.updater_id,r.updater,r.update_time
			"""
			+ SCOPE;

	/**
	 * @param context 事务绑定的 PG 上下文
	 */
	public JooqActionRunRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "ACTION_UNAVAILABLE", "动作存储不可用"));
	}

	/**
	 * @param actor 原发起人
	 * @param actionId 动作标识或空串
	 * @param objectId 对象标识或空串
	 * @param page 页码
	 * @param size 每页条数
	 * @return 当前发起人的执行历史
	 */
	public AccessPage<ActionRunDTO> list(AuthenticatedIdentity actor, String actionId, String objectId, int page,
			int size) {
		var db = requireDslContext();
		var action = actionId.isEmpty() ? null : parseUuid(actionId);
		var object = objectId.isEmpty() ? null : parseUuid(objectId);
		String filter = " and (?::uuid is null or r.action_id=?) and (?::uuid is null or r.object_id=? or lower(r.request->>'targetId')=?::text)";
		long total = db
			.fetchSingle("select count(*) " + SCOPE + filter, actor.issuer(), actor.subject(), action, action, object,
					object, object)
			.get(0, Long.class);
		var result = db.fetch(SELECT + filter + " order by r.create_time desc,r.id limit ? offset ?", actor.issuer(),
				actor.subject(), action, action, object, object, object, size, (page - 1) * size);
		return new AccessPage<>(result.map(this::mapActionRun), total);
	}

	/**
	 * @param actor 发起人
	 * @param requestId 幂等键
	 * @param lock 回调时锁定该请求直至提交
	 * @return 可信的动作记录
	 */
	public ActionRunDTO loadActionRun(AuthenticatedIdentity actor, String requestId, boolean lock) {
		var row = requireDslContext().fetchOne(SELECT + " and r.id=?" + (lock ? " for update of r" : ""),
				actor.issuer(), actor.subject(), parseUuid(requestId));
		if (row == null)
			throw new BusinessException(404, "ACTION_RUN_MISSING", "动作记录不存在或不可访问");
		return mapActionRun(row);
	}

	/**
	 * 同一个请求标识不能变更动作、身份、目标、版本或参数。JSONB 等值比较忽略参数键的排列顺序。
	 * @param actor 发起人
	 * @param actionId 动作标识
	 * @param request 本次命令
	 * @return 尚未领取返回空
	 */
	public Optional<ActionRunDTO> replay(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request) {
		var row = requireDslContext().fetchOne("""
				select issuer=? and subject=? and action_id=? and request=?::jsonb from ont_action_run where id=?
				""", actor.issuer(), actor.subject(), parseUuid(actionId), JSON.writeValueAsString(request),
				parseUuid(request.requestId()));
		if (row == null)
			return Optional.empty();
		if (!row.get(0, Boolean.class))
			throw new BusinessException(409, "ACTION_REQUEST_CONFLICT", "请求标识已被使用，请重新提交");
		return Optional.of(loadActionRun(actor, request.requestId(), false));
	}

	/**
	 * 只在核验真实审批凭证后使用，固定原请求和建模版本。
	 * @param actor 发起人
	 * @param requestId 请求标识
	 * @return 发起人提交的原始请求
	 */
	public ActionRequestDTO approvedRequest(AuthenticatedIdentity actor, String requestId) {
		var row = requireDslContext().fetchOne(
				"""
						select r.request::text from ont_action_run r
						join ont_action_type a on r.action_id=a.id
						join ont_object_type t on r.type_id=t.id
						left join ont_link_type l on a.link_type_id=l.id
						left join ont_object_type b on b.id=l.target_type_id
						where r.id=? and r.issuer=? and r.subject=? and r.status='PENDING'
						and a.version=r.release_no and t.version=r.type_version and l.version is not distinct from r.link_release
						and b.version is not distinct from r.target_version
						""",
				parseUuid(requestId), actor.issuer(), actor.subject());
		if (row == null)
			throw new BusinessException(409, "ACTION_MODEL_CHANGED", "审批期间模型已变更，请按最新定义重新提交");
		return JSON.readValue(row.get(0, String.class), ActionRequestDTO.class);
	}

	/**
	 * 同一标识仅第一个提交者可以执行。失败补记也遵守此条件，不能覆盖已提交的结果。
	 * @param actor 发起人
	 * @param actionId 动作标识
	 * @param request 本次命令
	 * @param status 初始状态
	 * @param message 安全的状态说明
	 * @return 是否首次领取
	 */
	public boolean insert(AuthenticatedIdentity actor, String actionId, ActionRequestDTO request, String status,
			String message) {
		ExecutionParentDTO source = ExecutionTracer.current(actor);
		return requireDslContext().execute(
				"""
						insert into ont_action_run(id,issuer,subject,action_id,type_id,type_version,link_release,target_version,release_no,name,
						    request,object_id,status,message,creator_id,creator,updater_id,updater,source_trace_id,source_span_id)
						select ?,a.issuer,?,a.id,a.type_id,t.version,l.version,b.version,?,a.definition->>'name',
						    ?::jsonb,?,?,?,?,?,?,?,?::uuid,?::uuid
						from ont_action_type a join ont_object_type t on t.id=a.type_id
						left join ont_link_type l on a.link_type_id=l.id
						left join ont_object_type b on b.id=l.target_type_id
						where a.id=? and a.issuer=? and a.deleted_at is null and t.issuer=a.issuer and t.subject=a.subject
						                  and (a.subject=? or (?='PENDING' and exists(select 1 from ont_object_security s where s.type_id=t.id and s.enabled)))
						on conflict(id) do nothing
						""",
				parseUuid(request.requestId()), actor.subject(), request.version(), JSON.writeValueAsString(request),
				request.objectId().isEmpty() ? null : parseUuid(request.objectId()), status, message, actor.subject(),
				actor.recordName(), actor.subject(), actor.recordName(), source == null ? null : source.traceId(),
				source == null ? null : source.spanId(), parseUuid(actionId), actor.issuer(), actor.subject(),
				status) == 1;
	}

	/**
	 * @param actor 发起人
	 * @param requestId 已验证审批决定的原请求
	 * @return 提交时的链路位置，无追踪记录时独立开始
	 */
	public ExecutionParentDTO executionParent(AuthenticatedIdentity actor, String requestId) {
		Record row = requireDslContext().fetchOne("""
				select source_trace_id,source_span_id from ont_action_run
				where id=? and issuer=? and subject=? and source_trace_id is not null
				""", parseUuid(requestId), actor.issuer(), actor.subject());
		return row == null ? null : new ExecutionParentDTO(row.get(0, String.class), row.get(1, String.class));
	}

	/**
	 * 唯一允许的状态转换是待执行到终态。补记失败和重复回调均不能改写终态。
	 * @param actor 原发起人
	 * @param requestId 请求标识
	 * @param status 对象侧终态
	 * @param message 安全的状态说明
	 * @param result 成功时的变更结果
	 * @return 动作结论
	 */
	public ActionRunDTO finish(AuthenticatedIdentity actor, String requestId, String status, String message,
			ActionResultDTO result) {
		var objectId = result == null || result.objectId().isEmpty() ? null : parseUuid(result.objectId());
		// 受保护写入只保留幂等回执，避免撤权或停用策略后从历史读到旧字段。
		String json = result == null ? null : JSON.writeValueAsString(result);
		int updated = requireDslContext().execute("""
				update ont_action_run r set status=?,message=?,result=case when exists(
				                select 1 from ont_action_type a left join ont_link_type l on l.id=a.link_type_id
				                join ont_object_security s on s.enabled and s.type_id in (r.type_id,l.target_type_id)
				                where a.id=r.action_id)
				                then ?::jsonb || '{"before":{},"after":{}}'::jsonb else ?::jsonb end,
				                object_id=coalesce(?,object_id),
				    updater_id=?,updater=?,update_time=now()
				where id=? and issuer=? and subject=? and status='PENDING'
				""", status, message, json, json, objectId, actor.subject(), actor.recordName(), parseUuid(requestId),
				actor.issuer(), actor.subject());
		if (updated != 1)
			throw new BusinessException(409, "ACTION_STATE_CHANGED", "动作执行状态已变更，请查看历史");
		return loadActionRun(actor, requestId, false);
	}

	private ActionRunDTO mapActionRun(Record row) {
		var result = row.get("result", String.class);
		return new ActionRunDTO(row.get("id", String.class), row.get("action_id", String.class),
				row.get("name", String.class), row.get("release_no", Long.class), row.get("status", String.class),
				row.get("message", String.class), result == null ? null : JSON.readValue(result, ActionResultDTO.class),
				recordAudit(row));
	}

}
