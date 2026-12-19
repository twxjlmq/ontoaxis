package io.ontoaxis.aip.repository.impl;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.aip.dto.AgentTraceDTO;
import io.ontoaxis.aip.dto.AiLogicRunSummaryDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

/**
 * AI 函数执行历史。按本人、函数和请求唯一定位，分页不加载轨迹正文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAiLogicRunRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String SCOPE = """
			from ont_aip_logic_run r join ont_aip_logic a on a.id=r.logic_id
			where a.id=? and a.issuer=? and a.subject=? and a.deleted_at is null and r.creator_id=a.subject
			""";

	private static final String SUMMARY = """
			select r.request_id,r.release_no,
			    case when r.status='RUNNING' and r.expires_at<=now() then 'FAILED' else r.status end as status,
			    case when r.status='RUNNING' and r.expires_at<=now() then 'AI_LOGIC_TIMEOUT'
			        else r.error_code end as error_code,
			    case when r.status='RUNNING'
			        then (extract(epoch from least(now(),r.expires_at)-r.create_time)*1000)::bigint
			        else r.elapsed_ms end as elapsed_ms
			""";

	private final int timeoutSeconds;

	/**
	 * @param context 业务数据库
	 * @param timeoutSeconds 结果有效秒数，进程异常中断后过期状态不再显示运行中
	 */
	public JooqAiLogicRunRepository(Optional<DSLContext> context,
			@Value("${ontoaxis.aip.logic.run-timeout-seconds:900}") int timeoutSeconds) {
		super(context, () -> new BusinessException(503, "AI_LOGIC_RUN_UNAVAILABLE", "AI 函数运行存储不可用"));
		if (timeoutSeconds < 1 || timeoutSeconds > 86400)
			throw new IllegalArgumentException("AI 函数结果有效时间应为 1 至 86400 秒");
		this.timeoutSeconds = timeoutSeconds;
	}

	/**
	 * 在任何模型或外部调用前占用请求标识，重复调用不再次执行。
	 * @param actor 函数负责人
	 * @param id 函数标识
	 * @param release 函数发布版本，试跑为零
	 * @param requestId 本次请求
	 */
	public void start(AuthenticatedIdentity actor, String id, long release, String requestId) {
		int rows = requireDslContext().execute("""
				insert into ont_aip_logic_run(logic_id,request_id,release_no,creator_id,creator,
				    updater_id,updater,expires_at)
				select a.id,?,?,?,?,?,?,now()+?*interval '1 second' from ont_aip_logic a
				where a.id=? and a.issuer=? and a.subject=? and a.deleted_at is null
				and (?=0 or exists(select 1 from ont_aip_logic_revision v
				    where v.logic_id=a.id and v.version=? and v.published_at is not null))
				on conflict(logic_id,request_id) do nothing
				""", parseUuid(requestId), release, actor.subject(), actor.recordName(), actor.subject(),
				actor.recordName(), this.timeoutSeconds, parseUuid(id), actor.issuer(), actor.subject(), release,
				release);
		if (rows != 1)
			throw new BusinessException(409, "AI_LOGIC_RUN_CONFLICT", "函数不可用或请求已受理，请刷新历史");
	}

	/**
	 * @param actor 发起人
	 * @param id 函数标识
	 * @param requestId 已受理的请求
	 * @param spans 以根段的状态和耗时为准，失败仍允许写入
	 */
	public void finish(AuthenticatedIdentity actor, String id, String requestId, List<AgentSpanDTO> spans) {
		AgentSpanDTO root = spans.getFirst();
		int rows = requireDslContext().execute("""
				update ont_aip_logic_run r set status=?,elapsed_ms=?,error_code=?,trace=?::jsonb,
				    updater_id=?,updater=?,update_time=now()
				from ont_aip_logic a where r.logic_id=a.id and a.id=? and a.issuer=? and a.subject=?
				    and r.creator_id=a.subject and r.request_id=? and r.status='RUNNING'
				    and (? or (a.deleted_at is null and r.expires_at>clock_timestamp()))
				""", root.status(), root.elapsedMs(), root.errorCode(), JSON.writeValueAsString(spans), actor.subject(),
				actor.recordName(), parseUuid(id), actor.issuer(), actor.subject(), parseUuid(requestId),
				"FAILED".equals(root.status()));
		if (rows != 1)
			throw new BusinessException(409, "AI_LOGIC_RUN_STALE", "函数已删除或运行已失效，请刷新历史");
	}

	/**
	 * @param actor 发起人
	 * @param id 函数标识
	 * @param requestId 请求标识
	 * @return 当前请求的诊断信息
	 */
	public AgentTraceDTO trace(AuthenticatedIdentity actor, String id, String requestId) {
		Record row = requireDslContext().fetchOne(SUMMARY + ",r.trace::text as trace " + SCOPE + " and r.request_id=?",
				parseUuid(id), actor.issuer(), actor.subject(), parseUuid(requestId));
		if (row == null)
			throw new BusinessException(404, "AI_LOGIC_RUN_MISSING", "AI 函数运行不存在或不可访问");
		return new AgentTraceDTO(row.get("request_id", String.class), row.get("release_no", Long.class),
				row.get("status", String.class), row.get("elapsed_ms", Long.class),
				Arrays.asList(JSON.readValue(row.get("trace", String.class), AgentSpanDTO[].class)));
	}

	/**
	 * @param actor 发起人
	 * @param id 函数标识
	 * @param page 当前页
	 * @param size 每页条数
	 * @return 按开始时间倒序的运行摘要
	 */
	public AccessPage<AiLogicRunSummaryDTO> list(AuthenticatedIdentity actor, String id, int page, int size) {
		DSLContext db = requireDslContext();
		long count = db.fetchSingle("select count(*) " + SCOPE, parseUuid(id), actor.issuer(), actor.subject())
			.get(0, Long.class);
		List<AiLogicRunSummaryDTO> items = db
			.fetch(SUMMARY + """
					,r.creator_id,r.creator,r.create_time,r.updater_id,r.updater,r.update_time
					""" + SCOPE + " order by r.create_time desc,r.request_id limit ? offset ?", parseUuid(id),
					actor.issuer(), actor.subject(), size, (page - 1L) * size)
			.map(row -> new AiLogicRunSummaryDTO(row.get("request_id", String.class), row.get("release_no", Long.class),
					row.get("status", String.class), row.get("elapsed_ms", Long.class),
					row.get("error_code", String.class), recordAudit(row)));
		return new AccessPage<>(items, count);
	}

}
