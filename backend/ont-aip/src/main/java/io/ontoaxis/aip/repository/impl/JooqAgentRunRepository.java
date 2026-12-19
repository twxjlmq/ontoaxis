package io.ontoaxis.aip.repository.impl;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentHandoffDTO;
import io.ontoaxis.aip.dto.AgentMetricsDTO;
import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.dto.AgentRunSummaryDTO;
import io.ontoaxis.aip.dto.AgentSessionDTO;
import io.ontoaxis.aip.dto.AgentSessionTurnDTO;
import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.aip.dto.AgentStepDTO;
import io.ontoaxis.aip.dto.AgentTraceDTO;
import io.ontoaxis.aip.dto.AgentUsageDTO;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.jooq.DSLContext;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

/**
 * 以助手归属和发起人为边界统计调用。原子领取请求，结束时只保存诊断用的步骤摘要和动作引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAgentRunRepository extends AbstractJooqRepository {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqAgentRunRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	private static final String OWNER = """
			from ont_aip_agent_run r join ont_aip_agent a on a.id=r.agent_id
			where a.id=? and a.issuer=? and a.subject=? and a.deleted_at is null and r.creator_id=a.subject
			""";

	private static final String RUN_STATUS = """
			    case when status='RUNNING' and expires_at<=now() then 'FAILED' else status end as status,
			    case when status='RUNNING' and expires_at<=now()
			        then (extract(epoch from expires_at-r.create_time)*1000)::bigint
			        else elapsed_ms end as elapsed_ms
			""";

	private static final String SESSION = OWNER + " and r.release_no>0 and r.release_no=? ";

	private static final String REQUEST = """
			where agent_id=? and request_id=? and creator_id=?
			and exists (select 1 from ont_aip_agent a where a.id=ont_aip_agent_run.agent_id
			    and a.issuer=? and a.subject=ont_aip_agent_run.creator_id and a.deleted_at is null)
			""";

	private final ResourceAuditService resourceAuditService;

	private final int runTimeoutSeconds;

	/**
	 * @param context 业务库
	 * @param resourceAuditService 人工反馈与转入操作的提交后审计
	 * @param runTimeoutSeconds 接受运行结果的最长秒数
	 */
	public JooqAgentRunRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService,
			@Value("${ontoaxis.aip.agent.run-timeout-seconds:180}") int runTimeoutSeconds) {
		super(context, () -> new BusinessException(503, "AGENT_RUN_UNAVAILABLE", "助手运行存储不可用"));
		this.resourceAuditService = resourceAuditService;
		if (runTimeoutSeconds < 1 || runTimeoutSeconds > 86400)
			throw new IllegalArgumentException("助手结果有效时间应为 1 至 86400 秒");
		this.runTimeoutSeconds = runTimeoutSeconds;
	}

	/**
	 * @param actor 发起人
	 * @param id 本人助手标识
	 * @param input 仅使用会话、请求标识和发布版本
	 */
	public void start(AuthenticatedIdentity actor, String id, AgentRunDTO input) {
		int rows = requireDslContext().execute(
				"""
						insert into ont_aip_agent_run(agent_id,request_id,session_id,release_no,creator_id,creator,updater_id,updater,expires_at,keep_history)
						select a.id,?,?,?,?,?,?,?,now()+?*interval '1 second',? from ont_aip_agent a
						where a.id=? and a.issuer=? and a.subject=? and a.deleted_at is null
						and (?=0 or exists (select 1 from ont_aip_agent_revision v
						    where v.agent_id=a.id and v.version=? and v.published_at is not null))
						on conflict (agent_id,request_id) do nothing
						""",
				parseUuid(input.requestId()), parseUuid(input.sessionId()), input.release(), actor.subject(),
				actor.recordName(), actor.subject(), actor.recordName(), this.runTimeoutSeconds, input.keepHistory(),
				parseUuid(id), actor.issuer(), actor.subject(), input.release(), input.release());
		if (rows != 1) {
			LOG.debug("助手调用未受理 release={} duplicateOrUnavailable=true", input.release());
			throw new BusinessException(409, "AGENT_REQUEST_CONFLICT", "助手版本不可用或此请求已经受理，请刷新");
		}
	}

	/**
	 * @param actor 发起人
	 * @param id 本人助手
	 * @param requestId 唯一请求
	 * @param answer 执行失败时为空，不读取答复和变量值
	 * @param elapsedMs 执行耗时
	 * @param steps 已经执行的步骤摘要
	 * @param question 仅明确保留的本轮问题，其他情况为空
	 * @param spans 本次调用的完整诊断摘要
	 */
	public void complete(AuthenticatedIdentity actor, String id, String requestId, AgentAnswerDTO answer,
			long elapsedMs, List<AgentStepDTO> steps, String question, List<AgentSpanDTO> spans) {
		boolean action = answer != null && !answer.actionId().isBlank();
		int rows = requireDslContext().execute("""
				update ont_aip_agent_run set status=?,elapsed_ms=?,steps=?::jsonb,trace=?::jsonb,
				    action_id=case when release_no>0 then ?::uuid end,
				    action_version=case when release_no>0 then ?::bigint end,
				    retained_question=case when keep_history then ? end,
				    retained_answer=case when keep_history then ? end,
				    updater_id=?,updater=?,update_time=now()
				""" + REQUEST + " and status='RUNNING' and (? or expires_at>clock_timestamp())",
				answer == null ? "FAILED" : "SUCCEEDED", elapsedMs, JSON.writeValueAsString(steps),
				JSON.writeValueAsString(spans), action ? parseUuid(answer.actionId()) : null,
				action ? answer.actionVersion() : null, question, question == null ? null : answer.answer(),
				actor.subject(), actor.recordName(), parseUuid(id), parseUuid(requestId), actor.subject(),
				actor.issuer(), answer == null);
		changed(rows);
	}

	/**
	 * 根据助手、签发方、调用人和请求联合查找，超时口径与运行列表一致。
	 * @param actor 当前用户
	 * @param id 本人助手
	 * @param requestId 运行请求
	 * @return 运行状态及诊断轨迹
	 * @throws BusinessException 调用不存在或不可见
	 */
	public AgentTraceDTO trace(AuthenticatedIdentity actor, String id, String requestId) {
		var row = requireDslContext().fetchOne(
				"select r.request_id,r.release_no,r.trace::text as trace," + RUN_STATUS + OWNER + " and r.request_id=?",
				parseUuid(id), actor.issuer(), actor.subject(), parseUuid(requestId));
		if (row == null)
			throw new BusinessException(404, "AGENT_RUN_MISSING", "助手运行不存在或不可访问");
		return new AgentTraceDTO(row.get("request_id", String.class), row.get("release_no", Long.class),
				row.get("status", String.class), row.get("elapsed_ms", Long.class),
				Arrays.asList(JSON.readValue(row.get("trace", String.class), AgentSpanDTO[].class)));
	}

	/**
	 * @param actor 当前用户
	 * @param id 本人助手
	 * @return 正式调用的使用量与最近有调用的版本
	 */
	public AgentMetricsDTO metrics(AuthenticatedIdentity actor, String id) {
		var db = requireDslContext();
		var row = db.fetchSingle("""
				select count(distinct session_id),count(distinct r.creator_id),
				    count(*) filter(where helpful is true),count(*) filter(where helpful is false),
				    count(*),count(*) filter(where status='FAILED' or (status='RUNNING' and expires_at<=now())),
				    coalesce(round(avg(elapsed_ms) filter(where status<>'RUNNING')),0)::bigint
				""" + OWNER + " and r.release_no>0", parseUuid(id), actor.issuer(), actor.subject());
		var usage = db
			.fetch("select r.release_no,count(*) " + OWNER
					+ " and r.release_no>0 group by r.release_no order by r.release_no desc limit 100", parseUuid(id),
					actor.issuer(), actor.subject())
			.map(item -> new AgentUsageDTO(item.get(0, Long.class), item.get(1, Long.class)));
		return new AgentMetricsDTO(row.get(0, Long.class), row.get(1, Long.class), row.get(2, Long.class),
				row.get(3, Long.class), row.get(4, Long.class), row.get(5, Long.class), row.get(6, Long.class), usage);
	}

	/**
	 * @param actor 当前用户
	 * @param id 本人助手
	 * @param page 页码
	 * @param size 每页条数
	 * @return 当前可见的调用摘要
	 */
	public AccessPage<AgentRunSummaryDTO> list(AuthenticatedIdentity actor, String id, int page, int size) {
		var db = requireDslContext();
		long count = db.fetchSingle("select count(*) " + OWNER, parseUuid(id), actor.issuer(), actor.subject())
			.get(0, Long.class);
		var rows = db.fetch("""
				select r.request_id,r.release_no,r.steps::text as steps,r.helpful,
				    r.creator_id,r.creator,r.create_time,r.updater_id,r.updater,r.update_time,
				""" + RUN_STATUS + OWNER + " order by r.create_time desc,r.request_id limit ? offset ?", parseUuid(id),
				actor.issuer(), actor.subject(), size, (page - 1L) * size);
		return new AccessPage<>(rows.map(row -> new AgentRunSummaryDTO(row.get("request_id", String.class),
				row.get("release_no", Long.class), row.get("status", String.class), row.get("elapsed_ms", Long.class),
				Arrays.asList(JSON.readValue(row.get("steps", String.class), AgentStepDTO[].class)),
				row.get("helpful", Boolean.class), recordAudit(row))), count);
	}

	/**
	 * @param actor 当前用户
	 * @param id 本人助手
	 * @param requestId 已完成正式调用
	 * @param helpful 是否有用
	 */
	public void feedback(AuthenticatedIdentity actor, String id, String requestId, boolean helpful) {
		int rows = requireDslContext().execute("""
				update ont_aip_agent_run set helpful=?,updater_id=?,updater=?,update_time=now()
				""" + REQUEST + " and status='SUCCEEDED' and release_no>0 and helpful is distinct from ?", helpful,
				actor.subject(), actor.recordName(), parseUuid(id), parseUuid(requestId), actor.subject(),
				actor.issuer(), helpful);
		if (rows == 0 && requireDslContext().fetchOne(
				"select 1 " + OWNER + " and r.request_id=? and r.status='SUCCEEDED' and r.release_no>0 and r.helpful=?",
				parseUuid(id), actor.issuer(), actor.subject(), parseUuid(requestId), helpful) != null)
			return;
		changed(rows);
		this.resourceAuditService.record(actor, "AIP_AGENT_FEEDBACK", id, "UPDATE");
	}

	/**
	 * @param actor 当前用户
	 * @param id 本人助手
	 * @param requestId 含动作建议的正式调用
	 * @return 锁住本次运行，重复转入可复用第一次建立的会话
	 */
	public AgentHandoffDTO lock(AuthenticatedIdentity actor, String id, String requestId) {
		var row = requireDslContext().fetchOne("select r.release_no,r.action_id,r.action_version,r.chat_id " + OWNER
				+ " and r.request_id=? and r.status='SUCCEEDED' and r.release_no>0 and r.action_id is not null for update of r",
				parseUuid(id), actor.issuer(), actor.subject(), parseUuid(requestId));
		if (row == null)
			throw new BusinessException(404, "AGENT_SUGGESTION_MISSING", "找不到可核对的正式动作建议");
		return new AgentHandoffDTO(id, row.get("release_no", Long.class), row.get("action_id", String.class),
				row.get("action_version", Long.class), row.get("chat_id", String.class));
	}

	/**
	 * 必须保留已经删除的助手对应的转入关联，防止丢失来源后把它当成普通人工会话执行。
	 * @param actor 当前用户
	 * @param chatId 已校验归属的会话
	 * @return 正式转入的来源，人工会话为空
	 */
	public Optional<AgentHandoffDTO> source(AuthenticatedIdentity actor, String chatId) {
		var row = requireDslContext().fetchOne("""
				select r.agent_id,r.release_no,r.action_id,r.action_version
				from ont_aip_agent_run r join ont_aip_chat c on c.id=r.chat_id
				where c.id=? and c.issuer=? and c.subject=?
				""", parseUuid(chatId), actor.issuer(), actor.subject());
		return Optional.ofNullable(row)
			.map(item -> new AgentHandoffDTO(item.get("agent_id", String.class), item.get("release_no", Long.class),
					item.get("action_id", String.class), item.get("action_version", Long.class), chatId));
	}

	/**
	 * @param actor 当前用户
	 * @param id 本人助手
	 * @param requestId 原始建议请求
	 * @param chatId 与本次运行关联的新会话
	 */
	public void bind(AuthenticatedIdentity actor, String id, String requestId, String chatId) {
		changed(requireDslContext().execute("""
				update ont_aip_agent_run set chat_id=?,updater_id=?,updater=?,update_time=now()
				""" + REQUEST + " and chat_id is null and action_id is not null", parseUuid(chatId), actor.subject(),
				actor.recordName(), parseUuid(id), parseUuid(requestId), actor.subject(), actor.issuer()));
	}

	/**
	 * @param actor 助手所有人
	 * @param id 助手标识
	 * @param release 固定发布版本
	 * @param page 页码
	 * @param size 每页条数
	 * @return 仅含时间和计数的会话目录
	 */
	public AccessPage<AgentSessionDTO> sessions(AuthenticatedIdentity actor, String id, long release, int page,
			int size) {
		var db = requireDslContext();
		long total = db
			.fetchSingle("select count(distinct r.session_id) " + SESSION, parseUuid(id), actor.issuer(),
					actor.subject(), release)
			.get(0, Long.class);
		var sessions = db.fetch("""
				select r.session_id,count(*),count(r.retained_question),max(r.create_time)
				""" + SESSION + "group by r.session_id order by max(r.create_time) desc,r.session_id limit ? offset ?",
				parseUuid(id), actor.issuer(), actor.subject(), release, size, (page - 1L) * size);
		return new AccessPage<>(sessions.map(row -> new AgentSessionDTO(row.get(0, String.class), release,
				row.get(1, Long.class), row.get(2, Long.class), row.get(3, OffsetDateTime.class).toInstant())), total);
	}

	/**
	 * @param actor 助手所有人
	 * @param id 助手标识
	 * @param release 固定发布版本
	 * @param sessionId 会话标识
	 * @param page 页码
	 * @param size 每页条数
	 * @return 通过运行授权复核后的问答，未留存的轮次只返回时间和状态
	 */
	public AccessPage<AgentSessionTurnDTO> turns(AuthenticatedIdentity actor, String id, long release, String sessionId,
			int page, int size) {
		var db = requireDslContext();
		String scope = SESSION + "and r.session_id=? ";
		long total = db
			.fetchSingle("select count(*) " + scope, parseUuid(id), actor.issuer(), actor.subject(), release,
					parseUuid(sessionId))
			.get(0, Long.class);
		if (total == 0)
			throw new BusinessException(404, "AGENT_SESSION_MISSING", "当前助手版本下没有此对话");
		var turns = db.fetch(
				"""
						select r.request_id,case when r.status='RUNNING' and r.expires_at<=now() then 'FAILED' else r.status end,
						    r.retained_question is not null,coalesce(r.retained_question,''),coalesce(r.retained_answer,''),
						    r.helpful,r.create_time
						"""
						+ scope + "order by r.create_time desc,r.request_id limit ? offset ?",
				parseUuid(id), actor.issuer(), actor.subject(), release, parseUuid(sessionId), size,
				(page - 1L) * size);
		return new AccessPage<>(turns.map(row -> new AgentSessionTurnDTO(row.get(0, String.class),
				row.get(1, String.class), row.get(2, Boolean.class), row.get(3, String.class), row.get(4, String.class),
				row.get(5, Boolean.class), row.get(6, OffsetDateTime.class).toInstant())), total);
	}

	/**
	 * 清除正文时也撤回在途请求的留存许可，避免模型稍后返回时恢复已清除的数据。
	 * @param actor 助手所有人
	 * @param id 助手标识
	 * @param release 固定发布版本
	 * @param sessionId 会话标识
	 */
	public void forget(AuthenticatedIdentity actor, String id, long release, String sessionId) {
		int rows = requireDslContext().execute("""
				update ont_aip_agent_run r set keep_history=false,retained_question=null,retained_answer=null,
				    updater_id=?,updater=?,update_time=now()
				from ont_aip_agent a where a.id=r.agent_id and a.id=? and a.issuer=? and a.subject=?
				    and a.deleted_at is null and r.creator_id=a.subject and r.release_no=? and r.release_no>0
				    and r.session_id=? and r.keep_history
				""", actor.subject(), actor.recordName(), parseUuid(id), actor.issuer(), actor.subject(), release,
				parseUuid(sessionId));
		if (rows > 0)
			this.resourceAuditService.record(actor, "AIP_AGENT_SESSION", id, "DELETE");
		LOG.debug("清除助手会话留存 release={} rows={}", release, rows);
	}

	/**
	 * @param rows 应当只匹配当前请求的一条记录
	 */
	private void changed(int rows) {
		if (rows != 1) {
			LOG.debug("助手运行状态冲突 affected={}", rows);
			throw new BusinessException(409, "AGENT_RUN_CONFLICT", "当前调用不支持此操作，请刷新");
		}
	}

}
