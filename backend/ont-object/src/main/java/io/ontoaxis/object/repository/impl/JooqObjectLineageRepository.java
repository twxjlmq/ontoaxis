package io.ontoaxis.object.repository.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.dto.LineageEventDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ObjectFieldImpactDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 只投影本域资源名称、标识和版本。成功与失败的运行都保留执行时的依赖，不返回属性值或错误详情。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqObjectLineageRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String TYPE_SCOPE = """
			t.issuer=? and t.subject=? and t.deleted_at is null and t.definition->>'visibility'<>'HIDDEN'
			""";

	private static final String LINK_SCOPE = """
			join ont_object_type s on s.id=l.source_type_id and s.issuer=l.issuer and s.subject=l.subject
			    and s.deleted_at is null and s.definition->>'visibility'<>'HIDDEN'
			join ont_object_type t on t.id=l.target_type_id and t.issuer=l.issuer and t.subject=l.subject
			    and t.deleted_at is null and t.definition->>'visibility'<>'HIDDEN'
			where l.issuer=? and l.subject=? and l.deleted_at is null
			""";

	private static final String ACTION_SCOPE = """
			from ont_action_type a join ont_object_type t on t.id=a.type_id and t.issuer=a.issuer and t.subject=a.subject
			where a.deleted_at is null and
			"""
			+ TYPE_SCOPE + """
					 and (a.link_type_id is null or exists (
					    select 1 from ont_link_type l
					""" + LINK_SCOPE + " and l.id=a.link_type_id))";

	/**
	 * @param context 业务数据库
	 */
	public JooqObjectLineageRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "OBJECT_LINEAGE_UNAVAILABLE", "本体血缘存储不可用"));
	}

	/**
	 * 一次展开当前发布定义的属性，先排除隐藏、非数据集来源及不匹配的字段，再按固定顺序截取。
	 * @param actor 类型负责人
	 * @param datasetId 规范化的数据集标识
	 * @param revision 已核验的数据集修订
	 * @param fields 该修订实际发布的列名
	 * @return 字段与对象属性的直接映射
	 */
	public List<ObjectFieldImpactDTO> findFieldImpacts(AuthenticatedIdentity actor, String datasetId, long revision,
			List<String> fields) {
		return requireDslContext()
			.fetch("""
					select p->>'field', t.code, t.version, p->>'code'
					from ont_object_type t
					cross join lateral jsonb_array_elements(t.definition->'properties') p
					where
					""" + TYPE_SCOPE + """
					and lower(t.definition->>'datasetId')=? and t.definition->>'revision'=?
					and p->>'source'='DATASET' and p->>'display'<>'HIDDEN'
					and p->>'field' in (select jsonb_array_elements_text(?::jsonb))
					order by t.code,t.id,p->>'code' limit 500
					""", actor.issuer(), actor.subject(), datasetId, Long.toString(revision),
					JSON.writeValueAsString(fields))
			.map(row -> new ObjectFieldImpactDTO(row.get(0, String.class), row.get(1, String.class),
					row.get(2, Long.class), row.get(3, String.class)));
	}

	/**
	 * @param actor 当前负责人
	 * @param dataset 是否允许携带数据集引用
	 * @param limit 数量上限
	 * @return 当前类型映射与可见属性的引用类型
	 */
	public List<LineageNodeDTO> types(AuthenticatedIdentity actor, boolean dataset, int limit) {
		return requireDslContext().fetch("""
				select t.id,t.version,
				    coalesce(nullif(trim(t.definition->>'pluralName'),''),t.definition->>'name') as name,
				    t.definition->>'status' as status,
				    t.definition->>'datasetId' as dataset,t.definition->>'revision' as revision,
				    array(select p->>'code' from jsonb_array_elements(t.definition->'properties') p
				        where p->>'display'<>'HIDDEN' and p->>'code'<>'') as properties,
				    (select jsonb_agg(distinct p->>'referenceTypeId')::text
				        from jsonb_array_elements(t.definition->'properties') p
				        where p->>'type'='REFERENCE' and p->>'display'<>'HIDDEN' and p->>'referenceTypeId'<>'') as refs
				from ont_object_type t where
				""" + TYPE_SCOPE + " order by t.update_time desc,t.id limit ?", actor.issuer(), actor.subject(), limit)
			.map(row -> {
				List<LineageInputDTO> inputs = dataset(row, dataset);
				String refs = row.get("refs", String.class);
				if (refs != null)
					for (String ref : JSON.readValue(refs, String[].class))
						inputs.add(new LineageInputDTO("OBJECT", ref, 0, "引用类型"));
				return new LineageNodeDTO("OBJECT", row.get("id", String.class), row.get("name", String.class),
						row.get("version", Long.class), row.get("status", String.class), inputs, null,
						List.of(row.get("properties", String[].class)));
			});
	}

	/**
	 * @param actor 当前负责人
	 * @param dataset 是否允许携带数据集引用
	 * @param limit 数量上限
	 * @return 两端类型均可见的关联及映射
	 */
	public List<LineageNodeDTO> links(AuthenticatedIdentity actor, boolean dataset, int limit) {
		return requireDslContext()
			.fetch("""
					select l.id,l.version,l.definition->>'forwardName' as name,'PUBLISHED' as status,
					    l.source_type_id,l.target_type_id,l.definition->>'datasetId' as dataset,
					    l.definition->>'revision' as revision,l.definition->>'mode' as mode,
					    l.definition->>'cardinality' as cardinality,l.definition->>'sourceField' as source_field,
					    l.definition->>'targetField' as target_field,
					    array(select distinct value from jsonb_each_text(l.definition->'attributes') order by value) as fields
					from ont_link_type l
					"""
					+ LINK_SCOPE + " order by l.update_time desc,l.id limit ?", actor.issuer(), actor.subject(), limit)
			.map(row -> {
				List<LineageInputDTO> inputs = dataset(row, dataset);
				inputs.add(endpoint(row, true));
				inputs.add(endpoint(row, false));
				return node("LINK", row, inputs);
			});
	}

	/** 外键关联中的附加属性来自外键端。中间表字段不是对象属性。 */
	private LineageInputDTO endpoint(Record row, boolean source) {
		String side = source ? "source" : "target";
		List<String> fields = new ArrayList<>();
		if ("FOREIGN_KEY".equals(row.get("mode"))) {
			fields.add(row.get(side + "_field", String.class));
			if (source != "ONE_TO_MANY".equals(row.get("cardinality")))
				fields.addAll(List.of(row.get("fields", String[].class)));
		}
		return new LineageInputDTO("OBJECT", row.get(side + "_type_id", String.class), 0, source ? "来源类型" : "目标类型",
				fields.stream().distinct().toList());
	}

	/**
	 * @param actor 当前负责人
	 * @param limit 数量上限
	 * @return 动作影响的对象及关联类型
	 */
	public List<LineageNodeDTO> actions(AuthenticatedIdentity actor, int limit) {
		return requireDslContext()
			.fetch("""
					select a.id,a.version,a.definition->>'name' as name,a.definition->>'status' as status,
					    a.type_id,a.link_type_id,a.definition->>'conditionField' as condition,a.definition->>'effect' as effect,
					    array(select jsonb_array_elements_text(a.definition->'parameters')) as fields
					"""
					+ ACTION_SCOPE + " order by a.update_time desc,a.id limit ?", actor.issuer(), actor.subject(),
					actor.issuer(), actor.subject(), limit)
			.map(row -> {
				List<LineageInputDTO> inputs = new ArrayList<>();
				String typeId = row.get("type_id", String.class);
				List<String> fields = List.of(row.get("fields", String[].class));
				inputs.add(new LineageInputDTO("OBJECT", typeId, 0, fields.isEmpty() ? "作用类型" : "写入属性", fields));
				String condition = row.get("condition", String.class);
				if (condition != null && !condition.isBlank())
					inputs.add(new LineageInputDTO("OBJECT", typeId, 0, "提交条件", List.of(condition)));
				if (row.get("link_type_id") != null)
					inputs.add(new LineageInputDTO("LINK", row.get("link_type_id", String.class), 0, "变更关联"));
				var action = node("ACTION", row, inputs);
				String effect = row.get("effect", String.class);
				// 多对多仅写关联，外键动作还受方向和所有端约束，不能按当前对象直接推断。
				if (!List.of("EDIT", "CREATE", "DELETE").contains(effect) || "DEPRECATED".equals(action.status()))
					return action;
				return action.withEvent(new LineageEventDTO(typeId, "EDIT".equals(effect) ? "UPDATE" : effect, ""));
			});
	}

	/**
	 * @param actor 当前负责人
	 * @param limit 数量上限
	 * @return 固定或动态集合的对象类型，不展开成员与条件
	 */
	public List<LineageNodeDTO> sets(AuthenticatedIdentity actor, int limit) {
		return requireDslContext().fetch("""
				select s.id,s.version,s.type_id,v.name,v.kind as status,
				    array(select distinct field from (
				        select f->>'property' as field from jsonb_array_elements(v.definition->'filters') f
				        union all select v.definition->>'sort'
				        union all select f->>'property' from jsonb_array_elements(v.definition->'expression') step
				          cross join lateral jsonb_array_elements(nullif(step->'filters','null'::jsonb)) f
				    ) used where field<>'' order by field) as fields
				from ont_object_set s join ont_object_set_version v on s.id=v.set_id and s.version=v.version
				join ont_object_type t on s.type_id=t.id and t.issuer=s.issuer and t.subject=s.subject
				where s.deleted_at is null and
				""" + TYPE_SCOPE + " order by s.update_time desc,s.id limit ?", actor.issuer(), actor.subject(), limit)
			.map(row -> node("SET", row, List.of(new LineageInputDTO("OBJECT", row.get("type_id", String.class), 0,
					"成员类型", List.of(row.get("fields", String[].class))))));
	}

	/**
	 * @param actor 当前负责人
	 * @param link 是否读取关联同步
	 * @param dataset 是否允许携带数据集引用
	 * @param limit 数量上限
	 * @return 每个可见类型的最近一次运行，按实际执行版本关联
	 */
	public List<LineageNodeDTO> sync(AuthenticatedIdentity actor, boolean link, boolean dataset, int limit) {
		String sql = link ? """
				select r.id,r.release_no as version,r.status,r.preview,r.type_id,l.definition->>'forwardName' as name,
				    h.definition->>'datasetId' as dataset,h.definition->>'revision' as revision
				from ont_link_type l join lateral (
				    select id,type_id,release_no,status,preview,create_time from ont_link_sync_run
				    where type_id=l.id order by create_time desc,id limit 1
				) r on true join ont_link_type_release h on h.type_id=l.id and h.release_no=r.release_no
				""" + LINK_SCOPE + " order by r.create_time desc,r.id limit ?" : """
				select r.id,r.release_no as version,r.status,r.preview,r.type_id,
				    coalesce(nullif(trim(t.definition->>'pluralName'),''),t.definition->>'name') as name,
				    r.dataset_id as dataset,r.revision
				from ont_object_type t join lateral (
				    select id,type_id,release_no,status,preview,started_at,dataset_id,revision from ont_object_sync_run
				    where type_id=t.id order by started_at desc,id limit 1
				) r on true where
				""" + TYPE_SCOPE + " order by r.started_at desc,r.id limit ?";
		return requireDslContext().fetch(sql, actor.issuer(), actor.subject(), limit).map(row -> {
			List<LineageInputDTO> inputs = dataset(row, dataset);
			long version = row.get("version", Long.class);
			inputs
				.add(new LineageInputDTO(link ? "LINK" : "OBJECT", row.get("type_id", String.class), version, "同步定义"));
			String name = row.get("name", String.class) + (row.get("preview", Boolean.class) ? " · 预览" : " · 同步");
			return new LineageNodeDTO("SYNC", row.get("id", String.class), name, version,
					row.get("status", String.class), List.copyOf(inputs));
		});
	}

	/**
	 * @param row 映射或运行记录
	 * @param allowed 数据集读取授权
	 * @return 后续可追加类型依赖的列表
	 */
	private List<LineageInputDTO> dataset(Record row, boolean allowed) {
		List<LineageInputDTO> inputs = new ArrayList<>();
		String id = row.get("dataset", String.class);
		if (allowed && id != null && !id.isBlank())
			inputs.add(new LineageInputDTO("DATASET", id, row.get("revision", Long.class), "数据集映射"));
		return inputs;
	}

	/**
	 * @param kind 资源类别
	 * @param row 资源摘要
	 * @param inputs 依赖关系
	 * @return 仅含展示元数据的节点
	 */
	private LineageNodeDTO node(String kind, Record row, List<LineageInputDTO> inputs) {
		return new LineageNodeDTO(kind, row.get("id", String.class), row.get("name", String.class),
				row.get("version", Long.class), row.get("status", String.class), List.copyOf(inputs));
	}

	/**
	 * @param actor 执行记录查询主体
	 * @param ids 已执行的资源标识
	 * @return 未删除且仍有权查看的资源名称
	 */
	public Map<String, String> executionNames(AuthenticatedIdentity actor, List<String> ids) {
		return requireDslContext()
			.fetch("select a.id,a.definition->>'name' " + ACTION_SCOPE
					+ " and a.id in (select value::uuid from jsonb_array_elements_text(?::jsonb))", actor.issuer(),
					actor.subject(), actor.issuer(), actor.subject(), JSON.writeValueAsString(ids))
			.intoMap(row -> row.get(0, String.class), row -> row.get(1, String.class));
	}

}
