package io.ontoaxis.aip.repository.impl;

import java.util.Arrays;
import java.util.Optional;

import io.ontoaxis.aip.dto.ObservationDTO;
import io.ontoaxis.aip.dto.ObservationQueryDTO;
import io.ontoaxis.aip.dto.ObservedRunDTO;
import io.ontoaxis.aip.dto.UsageBucketDTO;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.aip.dto.ResourceUsageDTO;
import org.jooq.DSLContext;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

/**
 * 同一条语句内限定当前主体可见的运行，再计算趋势及分页。仅展开模型段，不读取保留的问答和用户参数。 AI 函数的直接模型调用父段为 LLM，助手的模型父段为
 * ROUND，排除复制到父轨迹中的助手用量。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqObservabilityRepository extends AbstractJooqRepository {

	private final int resourceLimit;

	private static final JsonMapper JSON = new JsonMapper();

	private static final String QUERY = """
			with runs as (
			   select 'AGENT' as kind,a.id,v.definition->>'name' as name,r.release_no,r.request_id,r.create_time,
			       r.status,r.elapsed_ms,r.expires_at,coalesce(r.trace->0->>'errorCode','') as error_code,r.trace
			   from ont_aip_agent_run r join ont_aip_agent a on a.id=r.agent_id
			   join ont_aip_agent_revision v on v.agent_id=a.id and v.version=coalesce(nullif(r.release_no,0),a.version)
			   where ? and a.issuer=? and a.subject=? and a.deleted_at is null and r.creator_id=a.subject
			   union all
			   select 'AI_LOGIC',a.id,v.definition->>'name',r.release_no,r.request_id,r.create_time,
			       r.status,r.elapsed_ms,r.expires_at,r.error_code,r.trace
			   from ont_aip_logic_run r join ont_aip_logic a on a.id=r.logic_id
			   join ont_aip_logic_revision v on v.logic_id=a.id and v.version=coalesce(nullif(r.release_no,0),a.version)
			   where ? and a.issuer=? and a.subject=? and a.deleted_at is null and r.creator_id=a.subject
			), scoped as (
			   select kind,id,name,release_no,request_id,create_time,trace,
			       case when status='RUNNING' and expires_at<=now() then 'FAILED' else status end as state,
			       case when status='RUNNING' and expires_at<=now() then kind||'_TIMEOUT' else error_code end as error,
			       case when status='RUNNING' then greatest(0,extract(epoch from least(now(),expires_at)-create_time)*1000)::bigint
			           else elapsed_ms end as elapsed
			   from runs
			   where create_time>=now()-?*interval '1 day' and (?='' or id::text=?) and release_no=coalesce(?::bigint,release_no)
			), matched as materialized (
			   select r.kind,r.id,r.name,r.release_no,r.request_id,r.create_time,r.state,r.error,r.elapsed,
			       m.calls,m.reported,m.tokens
			   from scoped r cross join lateral (
			       select count(*) as calls,
			           count(*) filter(where s->>'inputTokens' is not null and s->>'outputTokens' is not null) as reported,
			           coalesce(sum(coalesce((s->>'inputTokens')::bigint,0)+coalesce((s->>'outputTokens')::bigint,0)),0)::bigint as tokens
			       from jsonb_array_elements(r.trace) as spans(s)
			       where s->>'kind'='MODEL' and (?='' or s->>'name'=?)
			           and (r.kind='AGENT' or r.trace->((s->>'parentId')::int-1)->>'kind'='LLM')
			   ) m
			   where (?='' or r.state=?) and (?='' or m.calls>0)
			       and elapsed between coalesce(?::bigint,0) and coalesce(?::bigint,elapsed)
			       and position(lower(?) in lower(concat_ws(' ',r.name,r.request_id::text,r.error)))>0
			), buckets as (
			   select coalesce(to_char(create_time at time zone 'UTC','YYYY-MM-DD'),'ALL') as bucket,
			       count(*) as executions,count(*) filter(where state='FAILED') as failures,
			       coalesce(percentile_disc(0.95) within group(order by elapsed) filter(where state<>'RUNNING'),-1) as "p95Ms",
			       coalesce(sum(calls),0) as calls,coalesce(sum(reported),0) as reported,coalesce(sum(tokens),0) as tokens
			   from matched group by grouping sets ((to_char(create_time at time zone 'UTC','YYYY-MM-DD')),())
			)
			select (select jsonb_agg(b order by bucket)::text from buckets b) as buckets,
			       coalesce((select jsonb_agg(p order by p."startedAt" desc,p.kind,p."resourceId",p."requestId")::text from (
			           select kind,id as "resourceId", name, release_no as release, request_id as "requestId",create_time as "startedAt",
			               state as status,elapsed as "elapsedMs",error as "errorCode",calls,reported,tokens
			           from matched order by create_time desc,kind,id,request_id limit ? offset ?
			       ) p),'[]') as items,
			  coalesce((select jsonb_agg(u)::text from (
			   select kind,id as "resourceId",sum(calls) as calls,sum(reported) as reported,sum(tokens) as tokens
			   from matched where ? group by kind,id order by max(create_time) desc,kind,id limit ?
			  ) u),'[]') as resources
			""";

	/**
	 * @param context 可选业务数据库
	 * @param resourceLimit 与血缘查询相同的模块节点上限
	 */
	public JooqObservabilityRepository(Optional<DSLContext> context,
			@Value("${ontoaxis.lineage.max-nodes-per-module:500}") int resourceLimit) {
		super(context, () -> new BusinessException(503, "AIP_OBSERVABILITY_UNAVAILABLE", "运行监控存储不可用"));
		this.resourceLimit = resourceLimit;
	}

	/**
	 * @param grant 当前主体与实时授权
	 * @param query 已核对的时间和筛选范围
	 * @return 同一数据库快照内的指标与明细
	 */
	public ObservationDTO executions(EffectiveAuthorizationDTO grant, ObservationQueryDTO query) {
		var actor = grant.identity();
		boolean agents = grant.permissions().contains("aip:agent:read") && !"AI_LOGIC".equals(query.kind());
		boolean logic = grant.permissions().contains("aip:logic:read") && !"AGENT".equals(query.kind());
		var row = requireDslContext().fetchSingle(QUERY, agents, actor.issuer(), actor.subject(), logic, actor.issuer(),
				actor.subject(), query.days(), query.resourceId(), query.resourceId(), query.release(), query.model(),
				query.model(), query.status(), query.status(), query.model(), query.minMs(), query.maxMs(),
				query.keyword(), query.pageSize(), (query.page() - 1L) * query.pageSize(),
				query.includeResources() && grant.permissions().contains("lineage:graph:read"), this.resourceLimit);
		var buckets = Arrays.asList(JSON.readValue(row.get("buckets", String.class), UsageBucketDTO[].class));
		var summary = buckets.stream().filter(b -> "ALL".equals(b.bucket())).findFirst().orElseThrow();
		return new ObservationDTO(summary, buckets.stream().filter(b -> !"ALL".equals(b.bucket())).toList(),
				Arrays.asList(JSON.readValue(row.get("items", String.class), ObservedRunDTO[].class)),
				Arrays.asList(JSON.readValue(row.get("resources", String.class), ResourceUsageDTO[].class)));
	}

}
