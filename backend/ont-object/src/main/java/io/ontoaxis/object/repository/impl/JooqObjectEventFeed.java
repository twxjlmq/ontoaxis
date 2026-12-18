package io.ontoaxis.object.repository.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectChangeDTO;
import io.ontoaxis.object.service.ObjectEventFeed;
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
public class JooqObjectEventFeed extends AbstractJooqRepository implements ObjectEventFeed {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String EVENTS = """
			from ont_object_type t join ont_graph_projection s on s.issuer=t.issuer and s.subject=t.subject
			join ont_graph_event g on g.scope_id=s.id and g.type_id=t.id and g.source_id is null
			join ont_object_event e on e.instance_id=g.entity_id and e.version=g.version
			""";

	private static final String SCOPE = """
			 where t.issuer=? and t.subject=? and t.id=? and t.deleted_at is null
			     and t.definition->>'visibility'<>'HIDDEN'
			""";

	/**
	 * @param context 当前对象库
	 */
	public JooqObjectEventFeed(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "OBJECT_UNAVAILABLE", "对象事件暂不可用"));
	}

	@Override
	public Map<String, String> propertyTypes(AuthenticatedIdentity actor, String typeId) {
		return Map.copyOf(this.requireDslContext()
			.fetch("""
					select p->>'code',p->>'type' from ont_object_type t
					join lateral (select definition from ont_object_type_release r where r.type_id=t.id
					    order by release_no desc limit 1) latest on true
					cross join lateral jsonb_array_elements(latest.definition->'properties') p
					""" + SCOPE + """
					and p->>'display'<>'HIDDEN' and exists(
					    select 1 from jsonb_array_elements(t.definition->'properties') c
					    where c->>'code'=p->>'code' and c->>'display'<>'HIDDEN')
					""", actor.issuer(), actor.subject(), this.parseUuid(typeId))
			.stream()
			.collect(java.util.stream.Collectors.toMap(row -> row.get(0, String.class),
					row -> row.get(1, String.class))));
	}

	@Override
	public long head(AuthenticatedIdentity actor, String typeId) {
		Record row = this.requireDslContext().fetchOne("""
				select coalesce(s.head,0) from ont_object_type t
				left join ont_graph_projection s on s.issuer=t.issuer and s.subject=t.subject
				""" + SCOPE, actor.issuer(), actor.subject(), this.parseUuid(typeId));
		if (row == null)
			throw missing();
		return row.get(0, Long.class);
	}

	@Override
	public List<ObjectChangeDTO> positions(AuthenticatedIdentity actor, String typeId, String kind, long cursor,
			int limit, boolean latest) {
		String order = latest ? " desc limit ?" : " asc limit ?";
		return this.requireDslContext()
			.fetch("""
					select g.position_no,e.instance_id,e.version,e.kind,e.action_request_id
					""" + EVENTS + SCOPE + " and g.position_no>? and (?='ANY' or e.kind=?) order by g.position_no"
					+ order, actor.issuer(), actor.subject(), this.parseUuid(typeId), cursor, kind, kind,
					latest ? 1 : limit)
			.map(row -> new ObjectChangeDTO(row.get("position_no", Long.class), row.get("instance_id", String.class),
					row.get("version", Long.class), row.get("kind", String.class), Map.of(), Map.of(),
					row.get("action_request_id", String.class)));
	}

	@Override
	public ObjectChangeDTO change(AuthenticatedIdentity actor, String typeId, long position) {
		Record row = this.requireDslContext()
			.fetchOne("""
					select e.instance_id,e.version,e.kind,e.action_request_id,e.properties::text as fields,
					    prev.properties::text as previous
					""" + EVENTS + """
					left join ont_object_event prev on prev.instance_id=e.instance_id and prev.version=e.version-1
					""" + SCOPE + " and g.position_no=?", actor.issuer(), actor.subject(), this.parseUuid(typeId),
					position);
		if (row == null)
			throw missing();
		Set<String> visible = properties(actor, typeId);
		if (visible.isEmpty())
			throw missing();
		return new ObjectChangeDTO(position, row.get("instance_id", String.class), row.get("version", Long.class),
				row.get("kind", String.class), values(row.get("fields", String.class), visible),
				values(row.get("previous", String.class), visible), row.get("action_request_id", String.class));
	}

	/**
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
