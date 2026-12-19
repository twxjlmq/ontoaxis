package io.ontoaxis.aip.repository.impl;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import io.ontoaxis.aip.dto.ExecutionPageDTO;
import io.ontoaxis.aip.dto.ExecutionLogsDTO;
import io.ontoaxis.aip.dto.ExecutionLogDTO;
import io.ontoaxis.aip.dto.ExecutionErrorDTO;
import io.ontoaxis.aip.dto.ExecutionModelDTO;

import io.ontoaxis.aip.dto.ExecutionTraceDTO;
import io.ontoaxis.aip.dto.ExecutionSpanDTO;
import io.ontoaxis.aip.dto.ExecutionChainDTO;
import io.ontoaxis.aip.dto.ExecutionFilterDTO;
import io.ontoaxis.aip.dto.ExecutionResourceDTO;
import io.ontoaxis.core.dto.ExecutionStartDTO;
import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 执行段不存业务参数。所有分组、排序、分页之前先匹配当前主体及可见资源。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqExecutionRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final int LIMIT = 500;

	// 模型段依附于真实调用它的助手或函数。缺少直接上游的模型段不会单独显示。
	private static final String VISIBLE = """
			with resources as (select * from jsonb_to_recordset(?::jsonb) as r(kind text,id text,name text)),
			visible as (
			select s.id,s.trace_id,s.parent_id,s.kind,s.resource_id,s.request_id,s.release_no,s.create_time,s.update_time,s.input_tokens,s.output_tokens,
			       case when s.kind='MODEL' then s.model else r.name end as name,
			       case when s.elapsed_ms is null and s.create_time<now()-interval '1 day' then 'TRACE_INCOMPLETE'
			            else s.error_code end as error_code,
			       case when s.elapsed_ms is null and s.create_time>=now()-interval '1 day' then 'RUNNING'
			            when s.error_code<>'' or s.elapsed_ms is null then 'FAILED' else 'SUCCEEDED' end as state,
			       coalesce(s.elapsed_ms,least(86400000,greatest(0,extract(epoch from now()-s.create_time)*1000)::bigint)) as elapsed
			from ont_aip_execution_span s
			left join ont_aip_execution_span m on s.kind='MODEL' and s.parent_id=m.id and s.trace_id=m.trace_id
			      and m.issuer=s.issuer and m.creator_id=s.creator_id and m.kind in ('AGENT','AI_LOGIC')
			join resources r on r.id=s.resource_id and r.kind=case when s.kind='MODEL' then m.kind else s.kind end
			where s.issuer=? and s.creator_id=?
			""";

	private static final String CHAINS = VISIBLE + """
			and s.create_time>=now()-?*interval '1 day'),
			ranked as (
			select v.*, row_number() over(partition by trace_id order by create_time,id) as sequence_no,
			  max(create_time+elapsed*interval '1 millisecond') over(partition by trace_id) as finished,
			  count(*) over(partition by trace_id) as span_count,
			  count(*) filter(where state='FAILED') over(partition by trace_id) as failures,
			  bool_or(state='RUNNING') over(partition by trace_id) as running,
			  bool_or((?='' or kind=?) and (?='' or state=?) and
			    position(lower(?) in lower(concat_ws(' ',name,trace_id,id,resource_id,request_id,error_code)))>0)
			    over(partition by trace_id) as matched
			from visible v),
			roots as (select * from ranked where sequence_no=1 and matched)
			select p.*,total from (select count(*) as total from roots) n left join lateral
			(select * from roots order by create_time desc,id limit ? offset ?) p on true
			order by p.create_time desc,p.id
			""";

	/**
	 * @param context 可选业务数据源
	 */
	public JooqExecutionRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "TRACE_UNAVAILABLE", "调用链存储不可用"));
	}

	/**
	 * @param start 当前实际调用
	 * @return 同一主体已经提交的上游执行段，定时任务重试沿用首次领取
	 */
	public ExecutionParentDTO parent(ExecutionStartDTO start) {
		var parent = start.parent();
		var actor = start.actor();
		if (parent != null) {
			boolean visible = requireDslContext().fetchOne("""
					select 1 from ont_aip_execution_span where id=? and trace_id=? and issuer=? and creator_id=?
					""", UUID.fromString(parent.spanId()), UUID.fromString(parent.traceId()), actor.issuer(),
					actor.subject()) != null;
			return visible ? parent : null;
		}
		if (!"AUTOMATION".equals(start.kind()) || start.requestId().isBlank())
			return null;
		var row = requireDslContext().fetchOne("""
				select trace_id,id from ont_aip_execution_span where issuer=? and creator_id=? and kind='AUTOMATION'
				 and resource_id=? and request_id=? order by create_time,id limit 1
				""", actor.issuer(), actor.subject(), start.resourceId(), start.requestId());
		return row == null ? null
				: new ExecutionParentDTO(row.get("trace_id", String.class), row.get("id", String.class));
	}

	/**
	 * @param start 授权后的调用
	 * @param position 本次定位
	 * @param parent 已核对的上游
	 */
	public void insert(ExecutionStartDTO start, ExecutionParentDTO position, ExecutionParentDTO parent) {
		var actor = start.actor();
		requireDslContext().execute(
				"""
						insert into ont_aip_execution_span(id,trace_id,parent_id,issuer,kind,resource_id,release_no,request_id,model,creator_id,creator)
						values(?,?,?,?,?,?,?,?,?,?,?)
						""",
				UUID.fromString(position.spanId()), UUID.fromString(position.traceId()),
				parent == null ? null : UUID.fromString(parent.spanId()), actor.issuer(), start.kind(),
				start.resourceId(), start.release(), start.requestId(), start.model(), actor.subject(),
				actor.recordName());
	}

	/**
	 * @param actor 执行人
	 * @param position 已记录调用
	 * @param elapsedMs 耗时
	 * @param inputTokens 输入计量
	 * @param outputTokens 输出计量
	 * @param errorCode 受控错误
	 */
	public void finish(AuthenticatedIdentity actor, ExecutionParentDTO position, long elapsedMs, String errorCode,
			Integer inputTokens, Integer outputTokens) {
		requireDslContext().execute(
				"""
						update ont_aip_execution_span set elapsed_ms=?,error_code=?,input_tokens=?,output_tokens=?,updater_id=?,updater=?,update_time=clock_timestamp()
						where id=? and trace_id=? and issuer=? and creator_id=? and elapsed_ms is null
						""",
				elapsedMs, errorCode, inputTokens, outputTokens, actor.subject(), actor.recordName(),
				UUID.fromString(position.spanId()), UUID.fromString(position.traceId()), actor.issuer(),
				actor.subject());
	}

	/**
	 * @param actor 执行人
	 * @param resources 可见范围
	 * @param f 过滤条件
	 * @return 以可见首段为入口的链路
	 */
	public ExecutionPageDTO chains(AuthenticatedIdentity actor, List<ExecutionResourceDTO> resources,
			ExecutionFilterDTO f) {
		var rows = requireDslContext().fetch(CHAINS, JSON.writeValueAsString(resources), actor.issuer(),
				actor.subject(), f.days(), f.kind(), f.kind(), f.status(), f.status(), f.keyword(), f.pageSize(),
				(f.page() - 1L) * f.pageSize());
		var items = rows.stream().filter(row -> row.get("id") != null).map(row -> {
			var root = span(row, "");
			int failures = row.get("failures", int.class);
			long duration = java.time.Duration.between(root.startedAt(), row.get("finished", Instant.class)).toMillis();
			return new ExecutionChainDTO(row.get("trace_id", String.class), root.startedAt(), duration,
					failures > 0 ? "FAILED" : row.get("running", boolean.class) ? "RUNNING" : "SUCCEEDED",
					row.get("span_count", int.class), failures, root);
		}).toList();
		return new ExecutionPageDTO(rows.getFirst().get("total", long.class), items);
	}

	/**
	 * @param actor 运行主体
	 * @param resources 当前可见范围
	 * @param traceId 链路编号，按请求反查时为空
	 * @param kind 反查类型
	 * @param resourceId 资源编号
	 * @param requestId 请求编号
	 * @return 可见执行段，排除不可见父标识
	 */
	public ExecutionTraceDTO trace(AuthenticatedIdentity actor, List<ExecutionResourceDTO> resources, String traceId,
			String kind, String resourceId, String requestId) {
		UUID id = traceId == null ? requireDslContext().fetchOptional("""
				select trace_id from ont_aip_execution_span where issuer=? and creator_id=? and kind=? and resource_id=?
				  and request_id=? order by create_time,id limit 1
				""", actor.issuer(), actor.subject(), kind, resourceId, requestId)
			.map(row -> row.get("trace_id", UUID.class))
			.orElse(null) : UUID.fromString(traceId);
		if (id == null)
			throw missing();
		var rows = requireDslContext().fetch(
				VISIBLE + """
						and s.trace_id=?), heads as (select * from visible order by create_time,id limit ?)
						select v.*,coalesce(p.id::text,'') as upstream from heads v left join heads p on v.parent_id=p.id order by v.create_time,v.id
						""",
				JSON.writeValueAsString(resources), actor.issuer(), actor.subject(), id, LIMIT + 1);
		if (rows.isEmpty())
			throw missing();
		return new ExecutionTraceDTO(id.toString(),
				rows.stream().limit(LIMIT).map(row -> span(row, row.get("upstream", String.class))).toList(),
				rows.size() > LIMIT);
	}

	/**
	 * 同一快照内分页事件和汇总指标，按执行段计量，开始和结束不会重复计费。
	 * @param actor 请求人
	 * @param resources 可见资源
	 * @param filter 时间窗、类型和检索词
	 * @param level 只筛选明细的日志等级
	 * @return 日志、错误与用量
	 */
	public ExecutionLogsDTO logs(AuthenticatedIdentity actor, List<ExecutionResourceDTO> resources,
			ExecutionFilterDTO filter, String level) {
		var rows = requireDslContext().fetch(
				VISIBLE + """
						and s.create_time>=now()-?*interval '1 day'),
						matched as (select * from visible where (?='' or kind=?) and
						position(lower(?) in lower(concat_ws(' ',name,trace_id,id,resource_id,request_id,error_code)))>0),
						events as (
						select v.*,e.* from matched v cross join lateral (values
						 ('STARTED','INFO',v.create_time),
						 (v.state,case when v.state='FAILED' then 'ERROR' else 'INFO' end,
						  case when v.state<>'RUNNING' then coalesce(v.update_time,v.create_time+interval '1 day') end)
						) e(event,level,occurred) where e.occurred is not null and (?='' or e.level=?)
						), errors as (
						select kind,error_code as code,count(*) as count,max(coalesce(update_time,create_time+interval '1 day')) as "lastAt",
						(array_agg(trace_id order by coalesce(update_time,create_time+interval '1 day') desc,id))[1] as "traceId"
						from matched where state='FAILED' group by kind,error_code order by count desc,kind,error_code limit 50
						), models as (
						select name as model,count(*) as calls,count(*) filter(where input_tokens is not null and output_tokens is not null) as reported,
						coalesce(sum(input_tokens),0) as "inputTokens",coalesce(sum(output_tokens),0) as "outputTokens" from matched
						where kind='MODEL' group by name order by calls desc,name limit 50
						), page as (select * from events order by occurred desc,id,event limit ? offset ?)
						select p.*,n.total,coalesce(parent.id::text,'') as upstream,
						case when p.id is null or row_number() over(order by p.occurred desc,p.id,p.event)=1 then
						coalesce((select jsonb_agg(e)::text from errors e),'[]') end as errors,
						case when p.id is null or row_number() over(order by p.occurred desc,p.id,p.event)=1 then
						coalesce((select jsonb_agg(m)::text from models m),'[]') end as models
						from (select count(*) as total from events) n left join page p on true left join visible parent on p.parent_id=parent.id
						order by p.occurred desc,p.id,p.event
						""",
				JSON.writeValueAsString(resources), actor.issuer(), actor.subject(), filter.days(), filter.kind(),
				filter.kind(), filter.keyword(), level, level, filter.pageSize(),
				(filter.page() - 1L) * filter.pageSize());
		var first = rows.getFirst();
		var entries = rows.stream()
			.filter(row -> row.get("id") != null)
			.map(row -> new ExecutionLogDTO(row.get("trace_id", String.class),
					span(row, row.get("upstream", String.class)), row.get("occurred", Instant.class),
					row.get("level", String.class), row.get("event", String.class)))
			.toList();
		return new ExecutionLogsDTO(first.get("total", long.class), entries,
				List.of(JSON.readValue(first.get("errors", String.class), ExecutionErrorDTO[].class)),
				List.of(JSON.readValue(first.get("models", String.class), ExecutionModelDTO[].class)));
	}

	private BusinessException missing() {
		return new BusinessException(404, "TRACE_NOT_FOUND", "未找到可见的调用链");
	}

	private ExecutionSpanDTO span(Record row, String parent) {
		return new ExecutionSpanDTO(row.get("id", String.class), parent, row.get("kind", String.class),
				row.get("resource_id", String.class), row.get("name", String.class), row.get("release_no", long.class),
				row.get("request_id", String.class), row.get("create_time", Instant.class),
				row.get("elapsed", long.class), row.get("state", String.class), row.get("error_code", String.class));
	}

}
