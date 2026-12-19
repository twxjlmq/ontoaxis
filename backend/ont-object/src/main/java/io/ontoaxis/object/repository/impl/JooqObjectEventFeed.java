package io.ontoaxis.object.repository.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectChangeDTO;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import org.jooq.Condition;
import org.jooq.impl.DSL;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 共享对象提交序号，按事件版本读取快照。构图进度、重建和投影重放均不参与读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqObjectEventFeed extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String EVENTS = """
			from ont_object_type t join ont_graph_projection s on s.issuer=t.issuer and s.subject=t.subject
			join ont_graph_event g on g.scope_id=s.id and g.type_id=t.id and g.source_id is null
			join ont_object_event e on e.instance_id=g.entity_id and e.version=g.version
			""";

	private static final String SCOPE = """
			 t.issuer={0} and (t.subject={1} or {2}) and t.id={3} and t.deleted_at is null
			     and t.definition->>'visibility'<>'HIDDEN'
			""";

	/**
	 * @param context 当前对象库
	 */
	public JooqObjectEventFeed(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "OBJECT_UNAVAILABLE", "对象事件暂不可用"));
	}

	/**
	 * 仅在已取得受保护类型的有效授权计划后，允许读取其他负责人的类型。
	 * @param actor 当前执行人
	 * @param typeId 订阅类型
	 * @param plan 本次读取的授权范围
	 * @return 负责人或已授权主体的类型范围
	 */
	private Condition scope(AuthenticatedIdentity actor, String typeId, ObjectSecurityPlanDTO plan) {
		return DSL.condition(SCOPE, DSL.val(actor.issuer()), DSL.val(actor.subject()), DSL.inline(plan.protectedType()),
				DSL.val(parseUuid(typeId)));
	}

	/**
	 * 授权字段在不同的行快照上独立解析。旧值和当前状态要分别通过同一行策略。
	 * @param plan 本次读取的授权范围
	 * @return 当前实例与事件行的联合约束
	 */
	private Condition visible(ObjectSecurityPlanDTO plan) {
		if (!plan.protectedType())
			return DSL.trueCondition();
		return DSL.condition("""
				  exists(select 1 from ont_object_instance now_row
				     where now_row.id=e.instance_id and now_row.type_id=t.id and now_row.deleted_at is null and ({0}))
				  and exists(select 1 from (select e.properties) as recorded where {0})
				""", plan.rows());
	}

	/**
	 * 历史聚合没有字段来源清单。存在任一曾公开而当前隐藏、移除或改型的属性时，不能继续使用旧值。
	 * @param actor 执行人
	 * @param typeId 来源类型
	 * @param plan 已解析的当前授权
	 * @return 是否需要拒绝历史输出
	 */
	public boolean restrictedHistory(AuthenticatedIdentity actor, String typeId, ObjectSecurityPlanDTO plan) {
		if (plan.protectedType())
			return true;
		var record = requireDslContext().fetchOne("""
				select exists(
				select 1 from ont_object_type t
				join ont_object_type_release r on r.type_id=t.id
				cross join lateral jsonb_array_elements(r.definition->'properties') p
				where {0} and p->>'display'<>'HIDDEN'
				and not exists(select 1 from jsonb_array_elements(t.definition->'properties') c
				where c->>'code'=p->>'code' and c->>'type'=p->>'type' and c->>'display'<>'HIDDEN'))
				""", scope(actor, typeId, plan));
		return record.get(0, Boolean.class) || propertyTypes(actor, typeId, plan).isEmpty();
	}

	/**
	 * 读取发布版与当前模型共同可用的属性。
	 * @param actor 当前执行人
	 * @param typeId 订阅类型
	 * @param plan 本次读取的授权范围
	 * @return 仍需按字段权限筛选的属性编码和类型
	 */
	public Map<String, String> propertyTypes(AuthenticatedIdentity actor, String typeId, ObjectSecurityPlanDTO plan) {
		return Map.copyOf(this.requireDslContext()
			.fetch("""
					select p->>'code',p->>'type' from ont_object_type t
					join lateral (select definition from ont_object_type_release r where r.type_id=t.id
					    order by release_no desc limit 1) latest on true
					cross join lateral jsonb_array_elements(latest.definition->'properties') p
					where {0}
					and p->>'display'<>'HIDDEN' and exists(
					    select 1 from jsonb_array_elements(t.definition->'properties') c
					    where c->>'code'=p->>'code' and c->>'display'<>'HIDDEN')
					""", scope(actor, typeId, plan))
			.stream()
			.collect(java.util.stream.Collectors.toMap(row -> row.get(0, String.class),
					row -> row.get(1, String.class))));
	}

	/**
	 * 采样时的字段以读取时仍有权参与计算的属性为限。
	 * @param actor 当前执行人
	 * @param typeId 订阅类型
	 * @param id 采样对象
	 * @param version 采样版本
	 * @param plan 本次读取的授权范围
	 * @param fields 获准参与计算的明文字段
	 * @return 当前仍允许计算的快照值
	 */
	public Map<String, String> sampledFields(AuthenticatedIdentity actor, String typeId, String id, long version,
			ObjectSecurityPlanDTO plan, Set<String> fields) {
		var row = requireDslContext().fetchOne("""
				select case when i.deleted_at is null then e.properties::text end as fields
				from ont_object_type t join ont_object_instance i on i.type_id=t.id
				join ont_object_event e on e.instance_id=i.id
				where {0} and i.id={1} and e.version={2} and {3}
				""", scope(actor, typeId, plan), DSL.val(parseUuid(id)), DSL.val(version), visible(plan));
		if (row == null)
			throw missing();
		return values(row.get("fields", String.class), fields);
	}

	/**
	 * 读取提交水位，只用于维持消费进度。
	 * @param actor 当前执行人
	 * @param typeId 订阅类型
	 * @param plan 本次读取的授权范围
	 * @return 事件流当前提交序号
	 */
	public long head(AuthenticatedIdentity actor, String typeId, ObjectSecurityPlanDTO plan) {
		Record row = this.requireDslContext().fetchOne("""
				select coalesce(s.head,0) from ont_object_type t
				left join ont_graph_projection s on s.issuer=t.issuer and s.subject=t.subject
				where {0}
				""", scope(actor, typeId, plan));
		if (row == null)
			throw missing();
		return row.get(0, Long.class);
	}

	/**
	 * 在排序及条数限制前过滤无权读取的事件。
	 * @param actor 当前执行人
	 * @param typeId 订阅类型
	 * @param kind 事件类别，ANY 表示全部
	 * @param cursor 上次消费序号
	 * @param limit 单次最多读取条数
	 * @param latest 是否只取最新一条
	 * @param plan 本次读取的授权范围
	 * @return 不包含业务属性的事件序列
	 */
	public List<ObjectChangeDTO> positions(AuthenticatedIdentity actor, String typeId, String kind, long cursor,
			int limit, boolean latest, ObjectSecurityPlanDTO plan) {
		String order = latest ? " desc limit {4}" : " asc limit {4}";
		return this.requireDslContext()
			.fetch("""
					select g.position_no,e.instance_id,e.version,e.kind,e.action_request_id,e.source_trace_id,e.source_span_id
					"""
					+ EVENTS
					+ " where {0} and {1} and g.position_no>{2} and ({3}='ANY' or e.kind={3}) order by g.position_no"
					+ order, scope(actor, typeId, plan), visible(plan), DSL.val(cursor), DSL.val(kind),
					DSL.val(latest ? 1 : limit))
			.map(row -> new ObjectChangeDTO(row.get("position_no", Long.class), row.get("instance_id", String.class),
					row.get("version", Long.class), row.get("kind", String.class), Map.of(), Map.of(),
					row.get("action_request_id", String.class), source(row)));
	}

	/**
	 * 失权后不返回原始事件或先前属性，审批恢复同样适用。
	 * @param actor 当前执行人
	 * @param typeId 订阅类型
	 * @param position 事件序号
	 * @param plan 本次读取的授权范围
	 * @param visible 获准参与计算的明文字段
	 * @return 当前授权内的事件与相邻前值
	 */
	public ObjectChangeDTO change(AuthenticatedIdentity actor, String typeId, long position, ObjectSecurityPlanDTO plan,
			Set<String> visible) {
		Condition previous = plan.protectedType()
				? DSL.condition("exists(select 1 from (select prev.properties) as prior_image where {0})", plan.rows())
				: DSL.trueCondition();
		Record row = this.requireDslContext()
			.fetchOne(
					"""
							select e.instance_id,e.version,e.kind,e.action_request_id,e.source_trace_id,e.source_span_id,e.properties::text as fields,
							    prev.properties::text as previous
							"""
							+ EVENTS
							+ """
									left join ont_object_event prev on prev.instance_id=e.instance_id and prev.version=e.version-1 and {0}
									where {1} and {2} and g.position_no={3}
									""",
					previous, scope(actor, typeId, plan), visible(plan), DSL.val(position));
		if (row == null || visible.isEmpty())
			throw missing();
		return new ObjectChangeDTO(position, row.get("instance_id", String.class), row.get("version", Long.class),
				row.get("kind", String.class), values(row.get("fields", String.class), visible),
				values(row.get("previous", String.class), visible), row.get("action_request_id", String.class),
				source(row));
	}

	/**
	 * 只有随对象事件一同提交的上游位置可以传给自动化。
	 * @param row 事件记录
	 * @return 已提交的上游追踪位置，未记录时为空
	 */
	private ExecutionParentDTO source(Record row) {
		String traceId = row.get("source_trace_id", String.class);
		return traceId == null ? null : new ExecutionParentDTO(traceId, row.get("source_span_id", String.class));
	}

	/**
	 * @param json 事件属性，前序版本不可见时为空
	 * @param visible 获准计算的属性编码
	 * @return 仅包含非空属性的值快照
	 */
	private Map<String, String> values(String json, Set<String> visible) {
		if (json == null)
			return Map.of();
		Map<String, String> result = new HashMap<>();
		JSON.readTree(json).properties().forEach(entry -> {
			if (visible.contains(entry.getKey()) && !entry.getValue().isNull())
				result.put(entry.getKey(), entry.getValue().asString());
		});
		return Map.copyOf(result);
	}

	/**
	 * @return 对不存在和不可访问返回相同提示
	 */
	private BusinessException missing() {
		return new BusinessException(404, "OBJECT_EVENT_MISSING", "对象类型或事件不可访问");
	}

}
