package io.ontoaxis.automation.repository.impl;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.automation.dto.ApprovalDecisionDTO;
import io.ontoaxis.automation.dto.AutomationApprovalDTO;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 将审批顺序绑定到不可变发布版本，以运行和步骤作为幂等键，串行提交每一级决定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAutomationApprovalRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String PARTICIPANT = """
			p.issuer=? and (p.creator_id=? or (p.status='PENDING' and p.reviewers->>(p.level_no-1)=?)
			or p.decisions @> jsonb_build_array(jsonb_build_object('subject',?::text)))
			""";

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 事务数据库
	 * @param resourceAuditService 操作审计
	 */
	public JooqAutomationApprovalRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "APPROVAL_UNAVAILABLE", "审批服务不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * 只允许本次运行所属发布版本定义的步骤发起审批。重试复用原决定。
	 * @param actor 规则所有人
	 * @param runId 运行标识
	 * @param release 发布号
	 * @param stepKey 固定步骤编码
	 * @param stepName 审批名称
	 * @param reviewers 按顺序排列的处理人
	 * @return 当前审批状态
	 */
	public String request(AuthenticatedIdentity actor, String runId, long release, String stepKey, String stepName,
			List<String> reviewers) {
		var db = requireDslContext();
		var run = parseUuid(runId);
		String subjects = JSON.writeValueAsString(reviewers);
		var created = db.fetchOptional(
				"""
						insert into ont_automation_approval(run_id,step_key,step_name,issuer,reviewers,creator_id,creator,updater_id,updater)
						select r.id,?,?,a.issuer,?::jsonb,?,?,?,? from ont_automation_run r
						join ont_automation_rule a on a.id=r.rule_id
						join ont_automation_release v on v.rule_id=r.rule_id and v.release_no=r.release_no
						where r.id=? and r.release_no=? and a.issuer=? and a.subject=? and r.status='RUNNING'
						  and exists(select 1 from jsonb_array_elements(v.definition->'steps') s
						    where s->>'key'=? and s->>'name'=? and s->>'kind'='APPROVAL' and s->'reviewers'=?::jsonb)
						on conflict(run_id,step_key) do nothing returning id
						""",
				stepKey, stepName, subjects, actor.subject(), actor.recordName(), actor.subject(), actor.recordName(),
				run, release, actor.issuer(), actor.subject(), stepKey, stepName, subjects);
		if (created.isPresent()) {
			this.resourceAuditService.record(actor, "AUTOMATION_APPROVAL",
					created.get().get("id", UUID.class).toString(), "CREATE");
			return "PENDING";
		}
		return db.fetchOptional("""
				select p.status from ont_automation_approval p join ont_automation_run r on r.id=p.run_id
				where p.run_id=? and r.release_no=? and p.step_key=? and p.step_name=? and p.reviewers=?::jsonb
				  and p.issuer=? and p.creator_id=?
				""", run, release, stepKey, stepName, subjects, actor.issuer(), actor.subject())
			.orElseThrow(() -> new BusinessException(409, "APPROVAL_STEP_CONFLICT", "审批步骤与运行版本不匹配"))
			.get(0, String.class);
	}

	/**
	 * 未轮到的审批人无权提前查看申请及其他审批人意见。
	 * @param actor 当前用户
	 * @param page 页码
	 * @param size 每页条数
	 * @return 本人参与的审批，优先展示待处理申请
	 */
	public AccessPage<AutomationApprovalDTO> list(AuthenticatedIdentity actor, int page, int size) {
		var db = requireDslContext();
		String subject = actor.subject();
		long total = db
			.fetchSingle("select count(*) from ont_automation_approval p where " + PARTICIPANT, actor.issuer(), subject,
					subject, subject)
			.get(0, Long.class);
		var items = db
			.fetch("""
					select p.id,p.run_id,v.definition->>'name' as rule_name,r.release_no,p.step_name,
					    v.definition->>'triggerType' as trigger_type,
					    coalesce((select jsonb_agg(step->>'name' order by pos)
					        from jsonb_array_elements(v.definition->'steps') with ordinality as steps(step,pos)
					        where pos>(select i from jsonb_array_elements(v.definition->'steps') with ordinality as chain(s,i)
					            where s->>'key'=p.step_key)), '[]'::jsonb)::text as following_steps,
					    coalesce(p.creator,p.creator_id) as applicant,p.level_no,jsonb_array_length(p.reviewers) as levels,
					    p.status,r.status in ('PENDING','RUNNING','RETRY') and p.status='PENDING'
					      and p.reviewers->>(p.level_no-1)=? as can_decide,
					    r.status as execution_status,p.create_time,p.decisions::text as decisions
					from ont_automation_approval p join ont_automation_run r on r.id=p.run_id
					join ont_automation_release v on v.rule_id=r.rule_id and v.release_no=r.release_no
					where
					"""
					+ PARTICIPANT + " order by can_decide desc,p.create_time desc,p.id limit ? offset ?", subject,
					actor.issuer(), subject, subject, subject, size, (page - 1) * size)
			.map(row -> new AutomationApprovalDTO(row.get("id", UUID.class).toString(),
					row.get("run_id", UUID.class).toString(), row.get("rule_name", String.class),
					row.get("release_no", Long.class), row.get("step_name", String.class),
					row.get("trigger_type", String.class),
					List.of(JSON.readValue(row.get("following_steps", String.class), String[].class)),
					row.get("applicant", String.class), row.get("level_no", Integer.class),
					row.get("levels", Integer.class), row.get("status", String.class),
					row.get("can_decide", Boolean.class), row.get("execution_status", String.class),
					row.get("create_time", OffsetDateTime.class).toInstant(), decisions(row)));
		return new AccessPage<>(items, total);
	}

	/**
	 * 以行锁重新确认当前处理人。相同决定可重放，已处理用户不能修改结论或推进下一级。
	 * @param actor 提交人
	 * @param id 审批请求
	 * @param approve 是否通过
	 * @param comment 处理意见
	 * @return 是否新增了决定
	 */
	public boolean decide(AuthenticatedIdentity actor, String id, boolean approve, String comment) {
		var db = requireDslContext();
		var approvalId = parseUuid(id);
		String subject = actor.subject();
		var row = db
			.fetchOptional(
					"""
							select p.decisions::text as decisions from ont_automation_approval p
							join ont_automation_run r on r.id=p.run_id
							where p.id=? and p.issuer=? and p.creator_id<>?
							  and ((r.status in ('PENDING','RUNNING','RETRY') and p.status='PENDING' and p.reviewers->>(p.level_no-1)=?)
							    or p.decisions @> jsonb_build_array(jsonb_build_object('subject',?::text)))
							for update of p for share of r
							""",
					approvalId, actor.issuer(), subject, subject, subject)
			.orElseThrow(() -> new BusinessException(404, "APPROVAL_NOT_FOUND", "未找到可处理的审批申请"));
		var previous = decisions(row).stream().filter(item -> subject.equals(item.subject())).findFirst();
		if (previous.isPresent()) {
			if (previous.get().approve() != approve || !comment.equals(previous.get().comment())) {
				throw conflict();
			}
			return false;
		}
		int updated = db.execute(
				"""
						update ont_automation_approval set
						    decisions=decisions || jsonb_build_array(jsonb_build_object('subject',?::text,'name',?::text,
						        'approve',?::boolean,'comment',?::text,'decidedAt',now())),
						    status=case when not ? then 'REJECTED' when level_no=jsonb_array_length(reviewers) then 'APPROVED' else 'PENDING' end,
						    level_no=level_no+case when ? and level_no<jsonb_array_length(reviewers) then 1 else 0 end,
						    updater_id=?,updater=?,update_time=now()
						where id=? and status='PENDING' and reviewers->>(level_no-1)=?
						""",
				subject, actor.recordName() == null ? subject : actor.recordName(), approve, comment, approve, approve,
				subject, actor.recordName(), approvalId, subject);
		if (updated != 1) {
			throw conflict();
		}
		this.resourceAuditService.record(actor, "AUTOMATION_APPROVAL", id, "UPDATE");
		return true;
	}

	/**
	 * @param row 审批记录
	 * @return 已提交的逐级决定
	 */
	private List<ApprovalDecisionDTO> decisions(Record row) {
		return List.of(JSON.readValue(row.get("decisions", String.class), ApprovalDecisionDTO[].class));
	}

	/**
	 * @return 冲突决定的统一提示
	 */
	private BusinessException conflict() {
		return new BusinessException(409, "APPROVAL_CONFLICT", "已有审批结论，请刷新后查看");
	}

}
