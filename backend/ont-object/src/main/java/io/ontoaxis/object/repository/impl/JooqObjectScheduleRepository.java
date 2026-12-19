package io.ontoaxis.object.repository.impl;

import java.time.OffsetDateTime;
import java.util.Optional;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.DueObjectScheduleDTO;
import io.ontoaxis.object.dto.ObjectScheduleDTO;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * 同步计划与执行周期的原子领取，配置版本阻止旧结果覆盖新设置。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqObjectScheduleRepository extends AbstractJooqRepository {

	private final ResourceAuditService resourceAuditService;

	/**
	 * 仅在实际操作时要求可用的 PG 连接。
	 * @param context 可缺省的事务数据库上下文
	 * @param resourceAuditService 资源操作审计服务
	 */
	public JooqObjectScheduleRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "SCHEDULE_UNAVAILABLE", "对象同步计划存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * 未配置的类型按默认关闭展示。
	 * @param typeId 对象类型标识
	 * @param release 固定的对象类型版本
	 * @return 当前配置或默认关闭状态
	 */
	public ObjectScheduleDTO loadSyncSchedule(String typeId, long release) {
		var row = requireDslContext().fetchOne("""
				select version,release_no,interval_minutes,next_run,last_result from ont_object_schedule where type_id=?
				""", parseUuid(typeId));
		if (row == null)
			return new ObjectScheduleDTO(0, release, 0, null, "");
		var next = row.get(3, OffsetDateTime.class);
		return new ObjectScheduleDTO(row.get(0, Long.class), row.get(1, Long.class), row.get(2, Integer.class),
				next == null ? null : next.toInstant(), row.get(4, String.class));
	}

	/**
	 * 区分首次创建与更新，锁定当前可用的类型版本。
	 * @param actor 授权入口解析的负责人
	 * @param id 资源的内部标识
	 * @param release 固定的对象类型版本
	 * @param version 计划并发版本，首次设置为零
	 * @param minutes 间隔分钟数，零表示停用
	 * @return 保存后的计划版本
	 */
	public void save(AuthenticatedIdentity actor, String id, long release, long version, int minutes) {
		var db = requireDslContext();
		var key = parseUuid(id);
		if (db.fetchOne(
				"""
						select id from ont_object_type where id=? and issuer=? and subject=? and version=? and deleted_at is null for update
						""",
				key, actor.issuer(), actor.subject(), release) == null)
			throw stale();
		int changed = version == 0
				? db.execute(
						"""
								insert into ont_object_schedule(type_id,release_no,interval_minutes,next_run,creator_id,creator,updater_id,updater)
								values(?,?,?,now()+make_interval(mins => nullif(?,0)),?,?,?,?) on conflict do nothing
								""",
						key, release, minutes, minutes, actor.subject(), actor.recordName(), actor.subject(),
						actor.recordName())
				: db.execute(
						"""
								update ont_object_schedule set release_no=?,interval_minutes=?,next_run=now()+make_interval(mins => nullif(?,0)),
								version=version+1,last_result='',updater_id=?,updater=?,update_time=now() where type_id=? and version=?
								""",
						release, minutes, minutes, actor.subject(), actor.recordName(), key, version);
		if (changed != 1)
			throw stale();
		resourceAuditService.record(actor, "OBJECT_SCHEDULE", id, version == 0 ? "CREATE" : "UPDATE");
	}

	/**
	 * 构造并发修改提示。
	 * @return 计划或类型版本冲突
	 */
	private BusinessException stale() {
		return new BusinessException(409, "STALE_SCHEDULE", "对象类型或计划已变更，请刷新后重试");
	}

	/**
	 * 跳过其它进程锁定的计划，先推进调度时间，不在外部查询期间持有行锁。
	 * @return 已推进触发时间的计划，没有到期任务时为空
	 */
	public Optional<DueObjectScheduleDTO> claim() {
		return requireDslContext().fetchOptional("""
				with due as (
				  select s.type_id,t.issuer,t.subject,t.owner_name from ont_object_schedule s
				  join ont_object_type t on t.id=s.type_id
				  where s.next_run<=now() and t.deleted_at is null
				  order by s.next_run,s.type_id limit 1 for update of s skip locked
				)
				update ont_object_schedule s set next_run=now()+make_interval(mins=>s.interval_minutes),
				  updater_id=due.subject,updater=left(due.owner_name,25),update_time=now()
				from due where s.type_id=due.type_id
				returning s.type_id,s.version,s.release_no,due.issuer,due.subject
				""")
			.map(row -> new DueObjectScheduleDTO(row.get(0, String.class), row.get(1, Long.class),
					row.get(2, Long.class), row.get(3, String.class), row.get(4, String.class)));
	}

	/**
	 * 已撤销或重新配置的计划不继承旧执行的结果。
	 * @param plan 已领取的计划版本及负责人
	 * @param result 可展示的本次结果摘要
	 * @param pause 权限或类型失效时停用计划
	 */
	public void finish(DueObjectScheduleDTO plan, String result, boolean pause) {
		requireDslContext().execute("""
				update ont_object_schedule set last_result=?,update_time=now(),
				  interval_minutes=case when ? then 0 else interval_minutes end,
				  next_run=case when ? then null else next_run end,
				  version=version+case when ? then 1 else 0 end
				where type_id=? and version=?
				""", result, pause, pause, pause, parseUuid(plan.typeId()), plan.version());
	}

}
