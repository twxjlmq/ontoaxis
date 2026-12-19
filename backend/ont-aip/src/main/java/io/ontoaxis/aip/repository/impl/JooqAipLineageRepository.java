package io.ontoaxis.aip.repository.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.ontoaxis.core.dto.LineageEvaluationDTO;
import io.ontoaxis.core.dto.LineageInputDTO;
import io.ontoaxis.core.dto.LineageNodeDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 以最新发布修订为准，未发布时展示工作稿。只查询依赖标识和完整运行的用例通过数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAipLineageRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	// 先限制主体和资源数量，再解析套件和依赖。各分支的表名和类型均为服务端常量。
	private static final String LOGIC = """
			select 'AI_LOGIC' as kind, a.id, a.update_time, v.version, v.published_at, v.definition,
			    e.name as suite_name, e.version as revision, e.cases, e.release_no as bound_release
			from ont_aip_logic a join ont_aip_logic_revision v on v.logic_id=a.id
			left join ont_aip_logic_eval e on e.logic_id=a.id
			where ? and a.issuer=? and a.subject=? and a.deleted_at is null
			    and v.version=coalesce(nullif(a.release_no,0),a.version)
			""";

	private static final String AGENT = """
			select 'AGENT' as kind, a.id, a.update_time, v.version, v.published_at, v.definition,
			    e.name as suite_name, e.version as revision, e.cases, null::bigint as bound_release
			from ont_aip_agent a join ont_aip_agent_revision v on v.agent_id=a.id
			left join ont_aip_agent_eval e on e.agent_id=a.id
			where ? and a.issuer=? and a.subject=? and a.deleted_at is null
			    and v.version=coalesce(nullif(a.release_no,0),a.version)
			""";

	private static final String SUITE = """
			select 'EVAL_SUITE' as kind,id,update_time,version,null as published_at,definition,
			    null as suite_name,version as revision,definition->'cases' as cases,0 as bound_release
			from ont_aip_eval_suite
			""" + JooqEvalSuiteRepository.VISIBLE + " and ? ";

	// 只取明确声明的引用。对象读取的 prompt 是属性编码，其他步骤的提示词或常量一律不投影。
	private static final String REFERENCES = """
			(select jsonb_agg(jsonb_build_object('kind',b->>'kind','id',b->>'resourceId','version',b->>'version',
			    'field',case when b->>'kind'='OBJECT_READ' then b->>'prompt' end,
			    'model',case when b->>'kind'='LLM' then b->>'model' end))::text
			    from jsonb_array_elements(t.definition->'blocks') b
			    where b->>'kind' in ('AGENT','FUNCTION','ACTION','OBJECT_READ','LLM')) as blocks,
			(select jsonb_agg(jsonb_build_object('kind','SET','id',s->>'id','version',s->>'version'))::text
			    from jsonb_array_elements(t.definition->'blocks') b
			    cross join lateral jsonb_each(nullif(b->'sets','null'::jsonb)) as entry(k,s)
			    where b->>'kind'='FUNCTION') as sets,
			(select jsonb_agg(jsonb_build_object('kind',u->>'kind','id',u->>'refId','version',u->>'version'))::text
			    from jsonb_array_elements(t.definition->'tools') u where u->>'refId'<>'') as tools,
			(select jsonb_agg(jsonb_build_object('kind','SET','id',v->>'setId','version',v->>'setVersion'))::text
			    from jsonb_array_elements(t.definition->'variables') v where v->>'kind'='OBJECT_SET') as variables,
			(select jsonb_agg(jsonb_build_object('kind','OBJECT','id',v->>'objectTypeId'))::text
			    from jsonb_array_elements(t.definition->'variables') v where v->>'kind'='OBJECT_SET') as types,
			t.definition->>'providerId' as provider,t.definition->>'providerVersion' as provider_version,
			t.definition->>'model' as model,
			(select jsonb_agg(jsonb_build_object('kind',u->>'kind','id',u->>'resourceId','version',u->>'release'))::text
			    from jsonb_array_elements(t.definition->'targets') u) as targets,
			(select jsonb_agg(jsonb_build_object('kind','LOGIC','id',c#>>'{scenario,preparation,resourceId}',
			    'version',c#>>'{scenario,preparation,release}'))::text from jsonb_array_elements(t.cases) c
			    where c#>>'{scenario,preparation,resourceId}'<>'') as preparations,
			(select jsonb_agg(jsonb_build_object('kind','SET','id',c->'source'->>'setId',
			    'version',c->'source'->>'setVersion'))::text
			    from jsonb_array_elements(t.cases) c where c->'source'->>'setId'<>'') as sources,
			(select jsonb_agg(jsonb_build_object('kind',c->>'matchMode','id',c->'grader'->>'resourceId',
			    'version',c->'grader'->>'version','model',c->'grader'->>'model'))::text
			    from jsonb_array_elements(coalesce(t.definition->'metrics',t.cases)) c
			    where c->>'matchMode' in ('FUNCTION','JUDGE')) as graders
			""";

	private static final String GRAPH = "with targets as (" + LOGIC + " union all " + AGENT + " union all " + SUITE
			+ """
					    order by update_time desc,kind,id limit ?
					)
					select t.kind,t.id,t.version,t.published_at,t.definition->>'name' as name,t.suite_name,t.revision,
					    coalesce(r.release_no,t.bound_release,t.version) as release_no,r.id as run_id,
					    jsonb_array_length(t.cases)*coalesce(jsonb_array_length(t.definition->'targets'),1) as total,
					    (select count(*) from (
					        select 1 from jsonb_array_elements(r.results) with ordinality as x(result,seq)
					        group by result->'target',coalesce(nullif((result->>'caseNumber')::int,0),seq)
					        having bool_and((result->>'status') is not distinct from 'PASSED')
					    ) passed_cases) as passed,
					""" + REFERENCES + """
					from targets t
					left join lateral (
					    select id,release_no,results from (
					        select id,release_no,started_at,results from ont_aip_logic_eval_run
					            where t.kind='AI_LOGIC' and logic_id=t.id and version=t.revision and full_suite
					                and experiment_id is null
					        union all
					        select id,release_no,started_at,results from ont_aip_agent_eval_run
					            where t.kind='AGENT' and agent_id=t.id and version=t.revision and full_suite
					        union all
					        select id,0 as release_no,started_at,results from ont_aip_eval_suite_run
					            where t.kind='EVAL_SUITE' and suite_id=t.id and version=t.revision and full_suite
					    ) runs order by started_at desc,id desc limit 1
					) r on true
					order by t.update_time desc,t.kind,t.id
					""";

	/**
	 * @param context 业务数据库
	 */
	public JooqAipLineageRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "AIP_LINEAGE_UNAVAILABLE", "AI 血缘存储暂不可用"));
	}

	/**
	 * @param actor 当前身份
	 * @param permissions 当前授权
	 * @param limit 包括评估集在内的总节点上限
	 * @return 仅本人可见的资源与依赖
	 */
	public List<LineageNodeDTO> findNodes(AuthenticatedIdentity actor, Set<String> permissions, int limit) {
		boolean logic = permissions.contains("aip:logic:read");
		boolean agents = permissions.contains("aip:agent:read");
		Result<Record> rows = requireDslContext().fetch(GRAPH, logic, actor.issuer(), actor.subject(), agents,
				actor.issuer(), actor.subject(), actor.issuer(), actor.subject(), logic, agents, limit);
		List<LineageNodeDTO> nodes = new ArrayList<>();
		for (Record row : rows) {
			if (nodes.size() >= limit)
				break;
			String kind = row.get("kind", String.class);
			String id = row.get("id", String.class);
			if ("EVAL_SUITE".equals(kind)) {
				nodes.add(suite(row, kind, id, permissions));
				continue;
			}
			List<LineageInputDTO> inputs = new ArrayList<>();
			addReferences(inputs, row.get("blocks", String.class), permissions, "函数步骤");
			addReferences(inputs, row.get("sets", String.class), permissions, "函数集合参数");
			addReferences(inputs, row.get("types", String.class), permissions, "集合类型");
			if (row.get("provider") != null && allowed("MODEL", permissions))
				inputs.add(new LineageInputDTO("MODEL", row.get("provider", String.class) + "/" + row.get("model"),
						row.get("provider_version", Long.class), "助手模型"));
			addReferences(inputs, row.get("tools", String.class), permissions, "助手工具");
			addReferences(inputs, row.get("variables", String.class), permissions, "集合变量");
			nodes.add(new LineageNodeDTO(kind, id, row.get("name", String.class), row.get("version", Long.class),
					row.get("published_at") == null ? "DRAFT" : "PUBLISHED", inputs.stream().distinct().toList()));
			if (row.get("revision") != null && nodes.size() < limit)
				nodes.add(suite(row, kind, id, permissions));
		}
		if (allowed("MODEL", permissions) && nodes.size() < limit)
			nodes.addAll(models(permissions.contains("system:llm-provider:read"), limit - nodes.size()));
		return List.copyOf(nodes);
	}

	/** 共享模型仅返回目录元数据。执行权限只能看到启用项，查看权限可核查停用模型影响。 */
	private List<LineageNodeDTO> models(boolean includeDisabled, int limit) {
		return requireDslContext().fetch("""
				select p.id,p.name,p.version,p.enabled,m.model from ont_llm_provider p
				cross join lateral unnest(string_to_array(p.models,',')) as m(model)
				where (? or p.enabled) and m.model<>''
				order by p.update_time desc nulls last,p.id,m.model limit ?
				""", includeDisabled, limit)
			.map(row -> new LineageNodeDTO("MODEL", row.get("id") + "/" + row.get("model"),
					row.get("name") + " · " + row.get("model"), row.get("version", Long.class),
					row.get("enabled", Boolean.class) ? "ENABLED" : "DISABLED", List.of()));
	}

	/** 套件绑定被测目标、样本集合与评估函数，未运行时不计作失败。 */
	private LineageNodeDTO suite(Record row, String kind, String id, Set<String> permissions) {
		String run = row.get("run_id", String.class);
		long release = row.get("release_no", Long.class);
		List<LineageInputDTO> inputs = new ArrayList<>();
		boolean standalone = "EVAL_SUITE".equals(kind);
		if (standalone) {
			addReferences(inputs, row.get("targets", String.class), permissions, "评估目标");
			addReferences(inputs, row.get("preparations", String.class), permissions, "准备函数");
		}
		else
			inputs.add(new LineageInputDTO(kind, id, release, "评估目标"));
		addReferences(inputs, row.get("sources", String.class), permissions, "用例来源");
		addReferences(inputs, row.get("graders", String.class), permissions, "自定义评估器");
		int passed = row.get("passed", Integer.class);
		int total = row.get("total", Integer.class);
		String status = run == null ? "PENDING" : passed == total ? "SUCCEEDED" : "FAILED";
		return new LineageNodeDTO(standalone ? kind : kind + "_EVAL", id,
				row.get(standalone ? "name" : "suite_name", String.class), row.get("revision", Long.class), status,
				inputs.stream().distinct().toList(),
				new LineageEvaluationDTO(run == null ? "" : run, release, passed, total));
	}

	/** 资源类型只从已知映射中选取，不能把工具参数、指令或用户自定义名称带到依赖边。 */
	static void addReferences(List<LineageInputDTO> inputs, String references, Set<String> permissions, String label) {
		if (references == null)
			return;
		for (JsonNode ref : JSON.readTree(references)) {
			String source = ref.path("kind").asString("");
			String kind = switch (source) {
				case "CONTEXT_FUNCTION" -> "FUNCTION";
				case "LOGIC" -> "AI_LOGIC";
				case "LLM", "JUDGE" -> "MODEL";
				case "OBJECT_READ" -> "OBJECT";
				default -> source;
			};
			String id = ref.path("id").asString("");
			if (id.isBlank() || !allowed(kind, permissions))
				continue;
			String purpose = switch (source) {
				case "OBJECT_READ" -> "读取属性";
				case "JUDGE" -> "模型裁判";
				case "LLM" -> "步骤模型";
				default -> label;
			};
			if ("MODEL".equals(kind))
				id += "/" + ref.path("model").asString("");
			String field = "OBJECT_READ".equals(source) ? ref.path("field").asString("") : "";
			inputs.add(new LineageInputDTO(kind, id, ref.path("version").asLong(0), purpose,
					field.isBlank() ? List.of() : List.of(field)));
		}
	}

	/** 先筛操作权限，应用层还会按两端节点实际可见性过滤。 */
	private static boolean allowed(String kind, Set<String> permissions) {
		boolean objects = permissions.contains("object:type:read") && permissions.contains("object:instance:read");
		return switch (kind) {
			case "AGENT" -> permissions.contains("aip:agent:read");
			case "AI_LOGIC" -> permissions.contains("aip:logic:read");
			case "MODEL" ->
				permissions.contains("system:llm-provider:read") || permissions.contains("system:llm-provider:execute");
			case "FUNCTION" -> permissions.contains("logic:function:read");
			case "OBJECT" -> objects;
			case "SET" -> objects && permissions.contains("object:set:read");
			case "LINK" -> objects && permissions.contains("object:link:read");
			case "ACTION" ->
				objects && permissions.contains("object:link:read") && permissions.contains("object:action:read");
			default -> false;
		};
	}

	/**
	 * @param actor 执行记录查询主体
	 * @param ids 已执行的资源标识
	 * @return 未删除且仍有权查看的资源名称
	 */
	public Map<String, String> agentNames(AuthenticatedIdentity actor, List<String> ids) {
		return requireDslContext().fetch("""
				select a.id,v.definition->>'name'
				from ont_aip_agent a join ont_aip_agent_revision v on v.agent_id=a.id
				    and v.version=coalesce(nullif(a.release_no,0),a.version)
				where a.issuer=? and a.subject=? and a.deleted_at is null
				    and a.id in (select value::uuid from jsonb_array_elements_text(?::jsonb))
				""", actor.issuer(), actor.subject(), JSON.writeValueAsString(ids))
			.intoMap(row -> row.get(0, String.class), row -> row.get(1, String.class));
	}

	/**
	 * @param actor 执行记录查询主体
	 * @param ids 已执行的资源标识
	 * @return 未删除且仍有权查看的资源名称
	 */
	public Map<String, String> logicNames(AuthenticatedIdentity actor, List<String> ids) {
		return requireDslContext().fetch("""
				select a.id,v.definition->>'name'
				from ont_aip_logic a join ont_aip_logic_revision v on v.logic_id=a.id
				    and v.version=coalesce(nullif(a.release_no,0),a.version)
				where a.issuer=? and a.subject=? and a.deleted_at is null
				    and a.id in (select value::uuid from jsonb_array_elements_text(?::jsonb))
				""", actor.issuer(), actor.subject(), JSON.writeValueAsString(ids))
			.intoMap(row -> row.get(0, String.class), row -> row.get(1, String.class));
	}

}
