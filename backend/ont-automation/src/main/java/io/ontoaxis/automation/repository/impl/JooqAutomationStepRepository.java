package io.ontoaxis.automation.repository.impl;

import java.util.List;
import java.util.Optional;
import io.ontoaxis.automation.dto.AutomationStepStateDTO;
import io.ontoaxis.automation.dto.AutomationWorkDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * 串行化同一规则的首次判定，维护逐步恢复所需的内部状态。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAutomationStepRepository extends AbstractJooqRepository {

	/**
	 * @param context 业务库连接
	 */
	public JooqAutomationStepRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "AUTOMATION_UNAVAILABLE", "自动化步骤存储不可用"));
	}

	/** 首次判定和上一次采样的快照。 */
	public record Evaluation(boolean evaluated, boolean admitted, Long count, Long previous) {
	}

	/**
	 * @return 先锁规则，再检查运行租约，防止两个工作线程同时通过冷却窗口
	 */
	public Evaluation lock(AutomationWorkDTO work) {
		var db = requireDslContext();
		db.fetchSingle("select id from ont_automation_rule where id=? for update", parseUuid(work.run().ruleId()));
		return db.fetchOptional("""
				select evaluated_at is not null,admitted_at is not null,sample_count,
				    (select p.sample_count from ont_automation_run p where p.rule_id=r.rule_id
				        and p.release_no=r.release_no and p.position_no<r.position_no and p.sample_count is not null
				        order by p.position_no desc limit 1)
				from ont_automation_run r where r.id=? and attempts=? and status='RUNNING'
				    and ready_at>clock_timestamp() for update of r
				""", parseUuid(work.lease().id()), work.lease().fence())
			.map(r -> new Evaluation(r.get(0, Boolean.class), r.get(1, Boolean.class), r.get(2, Long.class),
					r.get(3, Long.class)))
			.orElseThrow(() -> new BusinessException(409, "AUTOMATION_LEASE_LOST", "运行租约已失效"));
	}

	/**
	 * @param memberId 逐对象冷却的成员标识，普通规则为空
	 * @param ruleId 规则标识
	 * @param seconds 冷却秒数
	 * @return 是否仍在冷却窗口内，重新发布不会重置
	 */
	public boolean cooling(String ruleId, int seconds, String memberId) {
		return seconds > 0 && requireDslContext()
			.fetchOne(
					"""
							select exists(select 1 from ont_automation_run where rule_id=? and (?::uuid is null or event_id=?::uuid) and admitted_at>clock_timestamp()-? * interval '1 second')
							""",
					parseUuid(ruleId), memberId, memberId, seconds)
			.get(0, Boolean.class);
	}

	/** 只保存集合数量。未达到阈值时也须保留采样，供下一次判断是否进入。 */
	public void evaluate(String id, boolean admitted, Long count) {
		requireDslContext().execute(
				"""
						update ont_automation_run set evaluated_at=clock_timestamp(),admitted_at=case when ? then clock_timestamp() end,
						    sample_count=?,update_time=now(),updater=creator,updater_id=creator_id where id=?
						""",
				admitted, count, parseUuid(id));
	}

	/** 在任何效果执行之前生成并持久化每个步骤的独立请求号。 */
	public void initialize(String id) {
		requireDslContext().execute(
				"""
						insert into ont_automation_step(run_id,position_no,step_key,name,kind,creator_id,creator,updater_id,updater)
						select r.id,s.ord,s.item->>'key',s.item->>'name',s.item->>'kind',r.creator_id,r.creator,r.creator_id,r.creator
						from ont_automation_run r join ont_automation_release v on v.rule_id=r.rule_id and v.release_no=r.release_no
						cross join lateral jsonb_array_elements(v.definition->'steps') with ordinality s(item,ord)
						where r.id=?
						""",
				parseUuid(id));
	}

	/**
	 * @return 已确认的步骤及当前待执行项
	 */
	public List<AutomationStepStateDTO> states(String id) {
		return requireDslContext().fetch("""
				select position_no,effect_id,status,output_value,object_version from ont_automation_step
				where run_id=? order by position_no
				""", parseUuid(id))
			.map(r -> new AutomationStepStateDTO(r.get(0, Integer.class), r.get(1, String.class),
					r.get(2, String.class), r.get(3, String.class), r.get(4, Long.class)));
	}

	/** 与运行租约检查点在同一事务提交。 */
	public void save(String id, AutomationStepStateDTO state, String message) {
		int changed = requireDslContext().execute("""
				update ont_automation_step set status=?,message=?,output_value=?,object_version=?,update_time=now(),
				    updater_id=creator_id,updater=creator where run_id=? and effect_id=?
				""", state.status(), message, state.output(), state.objectVersion(), parseUuid(id),
				parseUuid(state.effectId()));
		if (changed != 1)
			throw new IllegalStateException("自动化步骤不存在");
	}

	/** 终结运行时清除临时计算结果并结束尚未执行的步骤。 */
	public void finish(String id) {
		requireDslContext().execute(
				"""
						update ont_automation_step set output_value=null,status=case when status='READY' then 'SKIPPED' else status end,
						    message=case when status='READY' then '未执行' else message end,update_time=now(),updater_id=creator_id,
						    updater=creator where run_id=? and (output_value is not null or status='READY')
						""",
				parseUuid(id));
	}

}
