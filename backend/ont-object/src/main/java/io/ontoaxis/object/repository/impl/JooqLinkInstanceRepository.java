package io.ontoaxis.object.repository.impl;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.LinkInstanceDTO;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.Map;
import java.util.ArrayList;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import java.util.UUID;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 双向关联浏览和显式解除，先核对两个端点的归属与可见性再分页。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqLinkInstanceRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String SCOPE = """
			 from ont_link_instance i
			 join ont_link_type l on l.id=i.type_id
			 join ont_link_type_release h on h.type_id=i.type_id and h.release_no=i.release_no
			 join endpoints s on s.id=i.source_id and s.type_id=l.source_type_id
			 join endpoints t on t.id=i.target_id and t.type_id=l.target_type_id
			 join ont_object_type a on a.id=s.type_id and a.issuer=l.issuer and a.subject=l.subject
			 join ont_object_type b on b.id=t.type_id and b.issuer=l.issuer and b.subject=l.subject
			 where l.issuer=? and (l.subject=? or (s.protected_type and t.protected_type)) and l.deleted_at is null and a.deleted_at is null and b.deleted_at is null
			 and a.definition->>'visibility'<>'HIDDEN' and b.definition->>'visibility'<>'HIDDEN'
			""";

	private static final String FILTER = """
			 and (cast(? as uuid) is null or i.type_id=?)
			 and (cast(? as uuid) is null or i.source_id=? or i.target_id=?)
			 and ((i.valid_to is not null)=?)
			 and (i.valid_to is not null or (s.deleted_at is null and t.deleted_at is null))
			""";

	private static final String SELECT = """
			 select i.id,i.type_id,i.source_id,i.target_id,s.type_id as source_type,t.type_id as target_type,
			 coalesce(nullif(s.properties->>(a.definition->>'titleProperty'),''),s.business_key) as source_title,
			 coalesce(nullif(t.properties->>(b.definition->>'titleProperty'),''),t.business_key) as target_title,
			 l.definition->>'forwardName' as forward_name,l.definition->>'reverseName' as reverse_name,
			 i.version,i.release_no,case when s.protected_type or t.protected_type then '' else coalesce(i.run_id::text,'') end as run_id,
			 case when s.protected_type or t.protected_type then '{}' else coalesce((select jsonb_object_agg(attr.key,attr.value)
			 from jsonb_each(i.properties) attr
			 where l.definition->'attributes'->>attr.key=h.definition->'attributes'->>attr.key
			 and (l.definition->>'mode'='DATASET' or exists(
			   select 1 from jsonb_array_elements(
			      (case when l.definition->>'cardinality'='ONE_TO_MANY' then b.definition else a.definition end)->'properties'
			   ) prop
			   where prop->>'code'=l.definition->'attributes'->>attr.key and prop->>'display'<>'HIDDEN'
			 ))),'{}'::jsonb)::text end as attributes,i.valid_from,i.valid_to,
			 s.protected_type or t.protected_type as restricted,i.creator_id,i.creator,i.create_time,i.updater_id,i.updater,i.update_time
			""";

	private final ResourceAuditService resourceAuditService;

	/**
	 * 业务解除由同一事务更新有效期与审计。
	 * @param context 可缺省的事务数据库上下文
	 * @param resourceAuditService 业务审计边界
	 */
	public JooqLinkInstanceRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "LINK_UNAVAILABLE", "关联存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * 两个方向复用相同可见性约束。
	 * @param actor 可信入口解析的负责人
	 * @param typeId 关联类型标识或空串
	 * @param outgoingOnly 是否仅查询作为来源端的记录
	 * @param objectId 任一端实例标识，空串表示不限
	 * @param history 是否只返回已关闭区间
	 * @param page 从一开始的页码
	 * @param size 每页条数
	 * @param plans 受保护的端点读取范围
	 * @return 当前页与同范围总量
	 */
	public AccessPage<LinkInstanceDTO> list(AuthenticatedIdentity actor, String typeId, String objectId,
			boolean outgoingOnly, boolean history, int page, int size, Map<String, ObjectSecurityPlanDTO> plans) {
		UUID type = typeId.isBlank() ? null : parseUuid(typeId);
		UUID object = objectId.isBlank() ? null : parseUuid(objectId);
		var db = requireDslContext();
		var params = new ArrayList<Object>();
		String with = "with " + ObjectEndpointScope.endpoints(db, plans, params);
		java.util.Collections.addAll(params, actor.issuer(), actor.subject(), type, type, object, object,
				outgoingOnly ? null : object, history);
		long total = db.fetchSingle(with + "select count(*) " + SCOPE + FILTER, params.toArray()).get(0, Long.class);
		params.add(size);
		params.add((page - 1) * size);
		var rows = db
			.fetch(with + SELECT + SCOPE + FILTER + " order by i.valid_from desc,i.id limit ? offset ?",
					params.toArray())
			.map(this::instance);
		return new AccessPage<>(rows, total);
	}

	/**
	 * 锁住同一类型，拒绝与读取中的全量快照交错。
	 * @param actor 可信入口解析的负责人
	 * @param id 待解除的关联实例
	 * @param version 期望版本，创建时为零
	 */
	public void unlink(AuthenticatedIdentity actor, String id, long version) {
		var db = requireDslContext();
		var key = parseUuid(id);
		var row = db.fetchOne(
				"with " + ObjectEndpointScope.endpoints(db, Map.of(), new ArrayList<>())
						+ "select l.id, i.create_action_id " + SCOPE + " and i.id=? for update of l,a,b",
				actor.issuer(), actor.subject(), key);
		if (row == null)
			throw new BusinessException(404, "LINK_MISSING", "关联实例不存在");
		if (row.get("create_action_id") != null)
			throw new BusinessException(409, "ACTION_LINK_REQUIRED", "请在对象浏览器中使用解除关联动作");
		if (db.execute(
				"""
						 update ont_link_instance i set valid_to=greatest(clock_timestamp(),valid_from+interval '1 microsecond'),
						 version=version+1,updater_id=?,updater=?,update_time=clock_timestamp()
						 where id=? and version=? and valid_to is null and not exists
						 (select 1 from ont_link_sync_run where type_id=i.type_id and status='RUNNING')
						""",
				actor.subject(), actor.recordName(), key, version) != 1)
			throw new BusinessException(409, "LINK_CHANGED", "关联已变更或正在同步，请刷新后重试");
		resourceAuditService.record(actor, "LINK_INSTANCE", id, "UPDATE");
	}

	/**
	 * 按接口约定排除空值并保留业务有效时间。
	 * @param row 已校验范围的查询结果
	 * @return 关联实例视图
	 */
	private LinkInstanceDTO instance(Record row) {
		var fields = new LinkedHashMap<String, String>();
		JSON.readTree(row.get("attributes", String.class)).properties().forEach(e -> {
			if (!e.getValue().isNull())
				fields.put(e.getKey(), e.getValue().asString());
		});
		var end = row.get("valid_to", OffsetDateTime.class);
		return new LinkInstanceDTO(row.get("id", String.class), row.get("type_id", String.class),
				row.get("source_id", String.class), row.get("target_id", String.class),
				row.get("source_type", String.class), row.get("target_type", String.class),
				row.get("source_title", String.class), row.get("target_title", String.class),
				row.get("forward_name", String.class), row.get("reverse_name", String.class),
				row.get("version", Long.class), row.get("release_no", Long.class), row.get("run_id", String.class),
				fields, row.get("valid_from", OffsetDateTime.class).toInstant(), end == null ? null : end.toInstant(),
				row.get("restricted", Boolean.class) ? new io.ontoaxis.core.dto.RecordAuditDTO(null, null, null)
						: recordAudit(row));
	}

}
