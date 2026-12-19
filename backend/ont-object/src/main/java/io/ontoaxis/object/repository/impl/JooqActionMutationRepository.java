package io.ontoaxis.object.repository.impl;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.LinkTypeDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import org.jooq.DSLContext;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 动作在锁定类型和关联端点后更新 PG 事实。实例写入、变更事件和关联有效期与动作结果共用事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqActionMutationRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	/**
	 * @param context 包含当前业务事务的可选数据库上下文
	 */
	public JooqActionMutationRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "ACTION_UNAVAILABLE", "动作存储不可用"));
	}

	/**
	 * 动作事务内部使用原值判定变更前后范围。只读已授权的行，调用方必须对输出重新投影。
	 * @param typeId 已授权的目标类型
	 * @param id 本次变更的实例
	 * @param plan 当前主体的行范围
	 * @return 未脱敏的事实值
	 */
	public ObjectInstanceDTO current(String typeId, String id, ObjectSecurityPlanDTO plan) {
		var row = requireDslContext().selectFrom("ont_object_instance")
			.where("type_id=? and id=? and deleted_at is null", parseUuid(typeId), parseUuid(id))
			.and(plan.rows())
			.fetchOne();
		if (row == null)
			throw new BusinessException(404, "INSTANCE_MISSING", "对象实例不存在");
		var values = new java.util.LinkedHashMap<String, String>();
		JSON.readTree(row.get("properties", String.class)).properties().forEach(entry -> {
			if (!entry.getValue().isNull())
				values.put(entry.getKey(), entry.getValue().asString());
		});
		return new ObjectInstanceDTO(id, row.get("business_key", String.class), row.get("title", String.class), values,
				row.get("version", Long.class), "", row.get("release_no", Long.class),
				row.get("deletion_candidate", Boolean.class), recordAudit(row));
	}

	/**
	 * 按固定顺序锁定动作涉及的类型，随后以真实执行人重新解析策略。
	 * @param actor 执行人
	 * @param source 动作类型
	 * @param target 关联目标或相同类型
	 */
	public void lockTypes(AuthenticatedIdentity actor, String source, String target) {
		var first = parseUuid(source);
		var second = parseUuid(target);
		var rows = requireDslContext().fetch("""
				select id from ont_object_type where issuer=? and id in (?,?) and deleted_at is null
				and definition->>'visibility'<>'HIDDEN' order by id for update
				""", actor.issuer(), first, second);
		if (rows.size() != (first.equals(second) ? 1 : 2))
			throw new BusinessException(404, "OBJECT_TYPE_MISSING", "动作目标不可用");
	}

	/**
	 * @param typeId 作用对象类型
	 * @param key 规范化的主键
	 */
	public void checkKey(String typeId, String key) {
		if (key == null || key.isBlank() || key.length() > 512)
			throw new BusinessException(422, "ACTION_KEY", "主键不能为空且不能超过 512 个字符");
		if (requireDslContext()
			.fetchSingle("select exists(select 1 from ont_object_instance where type_id=? and business_key=?)",
					parseUuid(typeId), key)
			.get(0, Boolean.class))
			throw conflict("已有对象使用该主键，已删除对象仍保留主键");
	}

	/**
	 * 批量限制引用值必须来自当前用户可见的有效对象。
	 * @param actor 执行人
	 * @param references 属性编码到目标类型的映射
	 * @param patch 本次变更属性
	 * @param lock 正式提交时对引用目标加共享锁，防止校验后被删除
	 */
	public void checkReferences(AuthenticatedIdentity actor, Map<String, String> references, Map<String, String> patch,
			boolean lock) {
		if (references.isEmpty())
			return;
		String query = """
				select i.id from jsonb_each_text(?::jsonb) p
				join ont_object_type t on t.id=p.value::uuid
				join ont_object_instance i on i.type_id=t.id and i.business_key=(?::jsonb)->>p.key
				where t.issuer=? and t.subject=? and t.deleted_at is null and t.definition->>'visibility'<>'HIDDEN'
				  and not exists (select 1 from ont_object_security guard where guard.type_id=t.id and guard.enabled)
				  and i.deleted_at is null and not i.deletion_candidate order by i.id
				""";
		if (requireDslContext()
			.fetch(lock ? query + " for share of i" : query, JSON.writeValueAsString(references),
					JSON.writeValueAsString(patch), actor.issuer(), actor.subject())
			.size() != references.size())
			throw conflict("引用对象不存在或已不可访问");
	}

	/**
	 * 不允许先改写受保护关系的外键，再依靠同步建立或移除边。
	 * @param typeId 外键所在类型
	 * @param changes 新建或实际改变的属性
	 * @param authorizedLink 已按两端校验过的关联类型，普通动作传空串
	 */
	public void checkProtectedKeys(String typeId, java.util.Collection<String> changes, String authorizedLink) {
		if (changes.isEmpty())
			return;
		var type = parseUuid(typeId);
		boolean forbidden = requireDslContext()
			.fetchSingle(
					"""
							select exists(select 1 from ont_link_type l
							    where l.deleted_at is null and l.definition->>'mode'='FOREIGN_KEY'
							                         and l.id is distinct from nullif(?,'')::uuid
							    and exists(select 1 from ont_object_security s where s.enabled and s.type_id in(l.source_type_id,l.target_type_id))
							    and case when l.definition->>'cardinality'='ONE_TO_MANY'
							        then l.target_type_id=? and jsonb_exists(?::jsonb,l.definition->>'targetField')
							        else l.source_type_id=? and jsonb_exists(?::jsonb,l.definition->>'sourceField') end)
							""",
					authorizedLink, type, JSON.writeValueAsString(changes), type, JSON.writeValueAsString(changes))
			.get(0, Boolean.class);
		if (forbidden)
			throw new BusinessException(403, "OBJECT_WRITE_DENIED", "请通过关联动作修改受保护关系的外键");
	}

	/**
	 * 已建立关系的外键必须与边一并修改，普通编辑不得造成端点与事实不一致。
	 * @param item 当前可见对象
	 * @param changes 普通编辑实际改变的字段，或关联动作独占的外键
	 * @param endingId 同一事务中即将关闭的关系标识，普通修改为空
	 */
	public void checkForeignKeys(ObjectInstanceDTO item, java.util.List<String> changes, String endingId) {
		var id = parseUuid(item.id());
		if (requireDslContext().fetchSingle("""
				select exists(select 1 from ont_link_instance i join ont_link_type l on i.type_id=l.id
				  where i.valid_to is null and l.definition->>'mode'='FOREIGN_KEY'
				              and i.id is distinct from nullif(?, '')::uuid
				  and ((i.source_id=? and l.definition->>'cardinality'<>'ONE_TO_MANY' and
				    (l.definition->>'sourceField') in (select jsonb_array_elements_text(?::jsonb)))
				  or (i.target_id=? and l.definition->>'cardinality'='ONE_TO_MANY' and
				    (l.definition->>'targetField') in (select jsonb_array_elements_text(?::jsonb)))))
				""", endingId, id, JSON.writeValueAsString(changes), id, JSON.writeValueAsString(changes))
			.get(0, Boolean.class))
			throw conflict("属性已用于当前关联，请先通过解除关联或建立关联动作修改");
	}

	/**
	 * 先与引用写入方的共享锁互斥，再在新语句中核对最新的有效引用。
	 * @param id 已授权的待删除对象
	 * @param lock 真正提交时锁定实例，预览不加锁
	 */
	public void checkDelete(String id, boolean lock) {
		var key = parseUuid(id);
		var db = requireDslContext();
		if (lock && db.fetchOne("select id from ont_object_instance where id=? and deleted_at is null for update",
				key) == null)
			throw conflict("对象已删除，请刷新");
		if (db.fetchSingle("""
				select exists(select 1 from ont_object_instance target
				join ont_object_type_reference ref on ref.target_id=target.type_id and ref.property_code<>'$replacement'
				join ont_object_instance referring on referring.type_id=ref.type_id
				where target.id=? and referring.id<>target.id and referring.deleted_at is null
				  and referring.properties->>ref.property_code=target.business_key)
				""", key).get(0, Boolean.class))
			throw conflict("该对象仍被其他对象的属性引用，请先移除引用");
		if (requireDslContext().fetchSingle("""
				select exists(select 1 from ont_link_instance where valid_to is null and (source_id=? or target_id=?))
				""", key, key).get(0, Boolean.class))
			throw conflict("该对象仍有关联，请先解除关联再删除");
	}

	/**
	 * @param actor 执行人
	 * @param id 新对象主键
	 * @param requestId 已绑定的动作请求标识
	 * @param type 当前模型版本
	 * @param key 业务主键
	 * @param title 展示标题
	 * @param values 初始属性
	 * @return 已写入的对象标识
	 */
	public String create(AuthenticatedIdentity actor, UUID id, String requestId, ObjectTypeSummaryDTO type, String key,
			String title, Map<String, String> values) {
		requireDslContext().execute(
				"""
						insert into ont_object_instance(id,type_id,business_key,title,properties,version,release_no,creator_id,creator,updater_id,updater)
						values(?,?,?,?,?::jsonb,1,?,?,?,?,?)
						""",
				id, parseUuid(type.id()), key, title, JSON.writeValueAsString(values), type.version(), actor.subject(),
				actor.recordName(), actor.subject(), actor.recordName());
		event(actor, requestId, id, "CREATE");
		return id.toString();
	}

	/**
	 * 只合并本次需要写入的属性，隐藏属性及来源快照保持不变。
	 * @param actor 执行人
	 * @param requestId 动作请求标识
	 * @param typeId 已核验归属的类型
	 * @param item 当前对象与预期版本
	 * @param title 提交后的标题
	 * @param patch 规范化的属性差异
	 * @param delete 是否为删除动作
	 */
	public void update(AuthenticatedIdentity actor, String requestId, String typeId, ObjectInstanceDTO item,
			String title, Map<String, String> patch, boolean delete) {
		var id = parseUuid(item.id());
		if (requireDslContext().execute("""
				update ont_object_instance set properties=properties || ?::jsonb,title=?,
				  deleted_at=case when ? then clock_timestamp() end,
				  version=version+1,updater_id=?,updater=?,update_time=clock_timestamp()
				where id=? and type_id=? and version=? and deleted_at is null
				""", JSON.writeValueAsString(patch), title, delete, actor.subject(), actor.recordName(), id,
				parseUuid(typeId), item.version()) != 1)
			throw conflict("对象版本已变化，请刷新后重新提交");
		event(actor, requestId, id, delete ? "DELETE" : "UPDATE");
	}

	/**
	 * @param actor 执行人
	 * @param requestId 动作请求标识
	 * @param id 对象标识
	 * @param kind 事件类型
	 */
	private void event(AuthenticatedIdentity actor, String requestId, UUID id, String kind) {
		ExecutionParentDTO source = ExecutionTracer.current(actor);
		requireDslContext().execute("""
				insert into ont_object_event(id,instance_id,action_request_id,version,kind,properties,
				    creator_id,creator,source_trace_id,source_span_id)
				select gen_random_uuid(),id,?,version,?,properties,?,?,?::uuid,?::uuid
				from ont_object_instance where id=?
				""", parseUuid(requestId), kind, actor.subject(), actor.recordName(),
				source == null ? null : source.traceId(), source == null ? null : source.spanId(), id);
	}

	/**
	 * 关联类型行锁确保两端基数校验与其他动作、全量同步互斥。
	 * @param type 方向和基数定义
	 * @param request 端点和关系的预期版本
	 * @param unlink 是否结束现有关联
	 */
	public void checkLink(LinkTypeDTO type, ActionRequestDTO request, boolean unlink) {
		var db = requireDslContext();
		var id = parseUuid(type.id());
		var source = parseUuid(request.objectId());
		var target = parseUuid(request.targetId());
		if (db.fetchSingle("select exists(select 1 from ont_link_sync_run where type_id=? and status='RUNNING')", id)
			.get(0, Boolean.class))
			throw conflict("关联正在同步，请稍后重试");
		if (unlink) {
			if (!db.fetchSingle("""
					select exists(select 1 from ont_link_instance where id=? and version=? and type_id=?
					  and source_id=? and target_id=? and valid_to is null)
					""", parseUuid(request.linkId()), request.linkVersion(), id, source, target).get(0, Boolean.class))
				throw conflict("关联不存在、端点不匹配或版本已变化");
			return;
		}
		var cardinality = type.definition().cardinality();
		boolean uniqueSource = "MANY_TO_ONE".equals(cardinality) || "ONE_TO_ONE".equals(cardinality);
		boolean uniqueTarget = "ONE_TO_MANY".equals(cardinality) || "ONE_TO_ONE".equals(cardinality);
		if (db.fetchSingle("""
				select exists(select 1 from ont_link_instance where type_id=? and valid_to is null and
				  ((source_id=? and target_id=?) or (? and source_id=?) or (? and target_id=?)))
				""", id, source, target, uniqueSource, source, uniqueTarget, target).get(0, Boolean.class))
			throw conflict("关联已存在或违反关联类型的基数约束");
	}

	/**
	 * @param actor 执行人
	 * @param id 新关联主键，解除时忽略
	 * @param type 已锁定的关联类型
	 * @param request 已验证的端点和关联版本
	 * @param attributes 由外键端可见属性映射而来
	 * @return 建立或结束的关联标识
	 */
	public String changeLink(AuthenticatedIdentity actor, UUID id, LinkTypeDTO type, ActionRequestDTO request,
			Map<String, String> attributes) {
		var db = requireDslContext();
		var action = parseUuid(request.requestId());
		if (!request.linkId().isEmpty()) {
			if (db.execute(
					"""
							update ont_link_instance set valid_to=greatest(clock_timestamp(),valid_from+interval '1 microsecond'),
							  end_action_id=?,version=version+1,updater_id=?,updater=?,update_time=clock_timestamp()
							where type_id=? and id=? and version=? and valid_to is null
							""",
					action, actor.subject(), actor.recordName(), parseUuid(type.id()), parseUuid(request.linkId()),
					request.linkVersion()) != 1)
				throw conflict("关联版本已变化，请刷新后重新提交");
			return request.linkId();
		}
		db.execute(
				"""
						insert into ont_link_instance(id,type_id,release_no,source_id,target_id,properties,valid_from,create_action_id,
						  creator_id,creator,updater_id,updater)
						values(?,?,?,?,?,?::jsonb,clock_timestamp(),?,?,?,?,?)
						""",
				id, parseUuid(type.id()), type.version(), parseUuid(request.objectId()), parseUuid(request.targetId()),
				JSON.writeValueAsString(attributes), action, actor.subject(), actor.recordName(), actor.subject(),
				actor.recordName());
		return id.toString();
	}

	/** 构造可由调用方处理的业务冲突。 */
	private BusinessException conflict(String message) {
		return new BusinessException(409, "ACTION_CONFLICT", message);
	}

}
