package io.ontoaxis.automation.repository.impl;

import java.util.Optional;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.UUID;
import io.ontoaxis.automation.config.AutomationProperties;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationEventDTO;
import io.ontoaxis.automation.dto.AutomationProgressDTO;
import io.ontoaxis.automation.dto.AutomationSubscriptionDTO;
import io.ontoaxis.automation.dto.AutomationWorkDTO;
import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.web.task.TaskLease;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 自动化独立游标和持久运行队列。数据库时钟控制领取、接管和步骤推进。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAutomationQueueRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private final AutomationProperties automationProperties;

	/**
	 * @param context 业务数据库
	 * @param automationProperties 领取及恢复参数
	 */
	public JooqAutomationQueueRepository(Optional<DSLContext> context, AutomationProperties automationProperties) {
		super(context, () -> new BusinessException(503, "AUTOMATION_UNAVAILABLE", "自动化执行队列不可用"));
		this.automationProperties = automationProperties;
	}

	/**
	 * @return 已锁定的到期订阅及发布定义，其他实例跳过该行
	 */
	public Optional<AutomationSubscriptionDTO> subscription() {
		return this.requireDslContext()
			.fetchOptional(
					"""
							select a.id,a.issuer,a.subject,a.owner_name,a.latest_release,a.cursor_no,v.definition::text as definition
							from ont_automation_rule a join ont_automation_release v on v.rule_id=a.id and v.release_no=a.latest_release
							where a.enabled and a.next_poll_at<=now()
							order by a.next_poll_at,a.id limit 1 for update of a skip locked
							""")
			.map(row -> new AutomationSubscriptionDTO(row.get("id", String.class),
					row.get("latest_release", Long.class), actor(row), definition(row),
					row.get("cursor_no", Long.class)));
	}

	/**
	 * @return 已由发布事务锁定的上一订阅位置
	 */
	public long cursor(AuthenticatedIdentity actor, String id, long release) {
		return this.requireDslContext()
			.fetchSingle(
					"""
							select cursor_no from ont_automation_rule where id=? and issuer=? and subject=? and latest_release=? and enabled
							""",
					this.parseUuid(id), actor.issuer(), actor.subject(), release)
			.get(0, Long.class);
	}

	/** 入队和推进独立游标处于同一事务，来自其他自动化动作的事件不产生新链。 */
	public int enqueue(AutomationSubscriptionDTO subscription, AutomationEventDTO event) {
		var rule = subscription.definition();
		var actor = subscription.actor();
		return this.requireDslContext()
			.execute(
					"""
							insert into ont_automation_run(id,rule_id,release_no,position_no,event_id,event_version,kind,status,message,
							    function_status,action_status,notification_status,creator_id,creator,updater_id,updater,
							    source_trace_id,source_span_id)
							select ?,?,?,?,?,?,?,'QUEUED','等待处理',?,?,?,?,?,?,?,?::uuid,?::uuid
							where not exists(select 1 from ont_automation_run parent where parent.action_request_id=?)
							                     and not exists(select 1 from ont_automation_step s where s.effect_id=? and s.kind='ACTION')
							on conflict do nothing
							""",
					UUID.randomUUID(), this.parseUuid(subscription.id()), subscription.release(), event.position(),
					this.parseUuid(event.id()), event.version(), event.kind(), step(rule.functionId()),
					step(rule.actionId()), step(rule.notification()), actor.subject(), actor.recordName(),
					actor.subject(), actor.recordName(), event.source() == null ? null : event.source().traceId(),
					event.source() == null ? null : event.source().spanId(),
					event.actionRequestId() == null ? null : this.parseUuid(event.actionRequestId()),
					event.actionRequestId() == null ? null : this.parseUuid(event.actionRequestId()));
	}

	/**
	 * 在订阅锁内读取上一轮。缺失的基线不是空集合，不能将全量成员误认为新进入。
	 * @param subscription 当前已锁定订阅
	 * @return 上次命中的标识和版本
	 */
	public Map<String, Long> baseline(AutomationSubscriptionDTO subscription) {
		var row = requireDslContext().fetchOne(
				"select members::text from ont_automation_membership where rule_id=? and release_no=?",
				parseUuid(subscription.id()), subscription.release());
		if (row == null)
			throw new BusinessException(409, "AUTOMATION_BASELINE", "缺少当前规则的采样基线，请重新发布");
		Map<String, Long> result = new LinkedHashMap<>();
		JSON.readTree(row.get(0, String.class))
			.properties()
			.forEach(item -> result.put(item.getKey(), item.getValue().asLong()));
		return result;
	}

	/**
	 * @param subscription 已锁定的订阅及发布版本
	 * @param members 完整采样，仅含标识及版本
	 */
	public void replace(AutomationSubscriptionDTO subscription, Map<String, Long> members) {
		var actor = subscription.actor();
		requireDslContext().execute("""
				insert into ont_automation_membership(rule_id,release_no,members,creator_id,creator,updater_id,updater)
				values(?,?,?::jsonb,?,?,?,?)
				on conflict(rule_id) do update set release_no=excluded.release_no,members=excluded.members,
				    updater_id=excluded.updater_id,updater=excluded.updater,update_time=now()
				""", parseUuid(subscription.id()), subscription.release(), JSON.writeValueAsString(members),
				actor.subject(), actor.recordName(), actor.subject(), actor.recordName());
	}

	/**
	 * @param subscription 已锁定的订阅及发布版本
	 * @param minute 计划点
	 * @param members 本次应处理的成员，入队、基线和游标同时提交
	 * @return 实际新增运行数
	 */
	public int enqueueMembers(AutomationSubscriptionDTO subscription, long minute, Map<String, Long> members) {
		if (members.isEmpty())
			return 0;
		var rule = subscription.definition();
		var actor = subscription.actor();
		return requireDslContext().execute(
				"""
						insert into ont_automation_run(id,rule_id,release_no,position_no,event_id,event_version,kind,status,message,
						    function_status,action_status,notification_status,creator_id,creator,updater_id,updater)
						select gen_random_uuid(),?,?,?,m.key::uuid,m.value::bigint,?,'QUEUED','等待处理',?,?,?,?,?,?,?
						from jsonb_each_text(?::jsonb) m on conflict do nothing
						""",
				parseUuid(subscription.id()), subscription.release(), minute, "SET_" + rule.schedule().memberMode(),
				step(rule.functionId()), step(rule.actionId()), step(rule.notification()), actor.subject(),
				actor.recordName(), actor.subject(), actor.recordName(), JSON.writeValueAsString(members));
	}

	/**
	 * @return 未配置步骤无需执行
	 */
	private String step(String setting) {
		return setting.isBlank() ? "NONE" : "READY";
	}

	/** 仅持有订阅锁的轮询事务推进，不改变编辑版本。 */
	public void advance(AutomationSubscriptionDTO subscription, long cursor, int delayMs) {
		this.requireDslContext().execute("""
				update ont_automation_rule set cursor_no=?,next_poll_at=clock_timestamp()+? * interval '1 millisecond'
				where id=? and latest_release=? and enabled
				""", cursor, delayMs, this.parseUuid(subscription.id()), subscription.release());
	}

	/**
	 * @return 下一个运行及新租约，已过期的运行按失败次数恢复或转入死信
	 */
	public Optional<AutomationWorkDTO> claim() {
		Record row = this.requireDslContext()
			.fetchOne(
					"""
							with due as (
							    select q.id from ont_automation_run q where q.status in ('QUEUED','RUNNING','PENDING','RETRY')
							        and q.ready_at<=now() and (q.kind<>'OBJECT_SET' or q.evaluated_at is not null or not exists(
							                select 1 from ont_automation_run older where older.rule_id=q.rule_id and older.release_no=q.release_no
							                and older.position_no<q.position_no and older.kind='OBJECT_SET' and older.evaluated_at is null
							                and older.status in ('QUEUED','RUNNING','RETRY')))
							                order by q.ready_at,q.create_time,q.position_no,q.id limit 1 for update skip locked
							), claimed as (
							    update ont_automation_run r set attempts=r.attempts+1,
							        failures=r.failures+case when r.status='RUNNING' then 1 else 0 end,
							        ready_at=clock_timestamp()+? * interval '1 second',update_time=now(),
							        message='正在执行',status='RUNNING',updater_id=r.creator_id,updater=r.creator
							    from due where due.id=r.id returning r.*
							)
							select c.*,a.issuer,a.subject,a.owner_name,v.definition::text as definition
							from claimed c join ont_automation_rule a on a.id=c.rule_id
							join ont_automation_release v on v.rule_id=c.rule_id and v.release_no=c.release_no
							""",
					this.automationProperties.leaseSeconds());
		if (row == null)
			return Optional.empty();
		var run = JooqAutomationRunRepository.map(row);
		TaskLease lease = new TaskLease(run.id(), run.attempts(), "AUTOMATION", run.ruleId(), actor(row));
		String traceId = row.get("source_trace_id", String.class);
		ExecutionParentDTO source = traceId == null ? null
				: new ExecutionParentDTO(traceId, row.get("source_span_id", String.class));
		return Optional.of(new AutomationWorkDTO(lease, definition(row), run, row.get("position_no", Long.class),
				row.get("failures", Integer.class), row.get("action_request_id", String.class), source));
	}

	/** 只有仍持有当前租约的执行者可写入步骤结论，返回是否成功。 */
	public boolean checkpoint(TaskLease lease, AutomationProgressDTO progress) {
		return this.requireDslContext()
			.execute(
					"""
							update ont_automation_run set status=?,message=?,function_status=?,action_status=?,notification_status=?,
							    failures=?,ready_at=clock_timestamp()+? * interval '1 second',update_time=now(),
							    updater_id=creator_id,updater=creator
							where id=? and attempts=? and status='RUNNING' and ready_at>clock_timestamp()
							""",
					progress.status(), progress.message(), progress.functionStatus(), progress.actionStatus(),
					progress.notificationStatus(), progress.failures(), progress.delaySeconds(),
					this.parseUuid(lease.id()), lease.fence()) == 1;
	}

	/**
	 * @return 只用于定位执行人的持久化身份
	 */
	private AuthenticatedIdentity actor(Record row) {
		return new AuthenticatedIdentity(row.get("issuer", String.class), row.get("subject", String.class),
				row.get("owner_name", String.class));
	}

	/**
	 * @return 固定的发布快照
	 */
	private AutomationDefinitionDTO definition(Record row) {
		return JSON.readValue(row.get("definition", String.class), AutomationDefinitionDTO.class);
	}

}
