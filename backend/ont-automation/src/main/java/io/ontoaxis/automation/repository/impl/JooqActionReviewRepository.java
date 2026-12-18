package io.ontoaxis.automation.repository.impl;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.automation.dto.ActionReviewDTO;
import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.ReviewDecisionDTO;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 在参与人范围内查询审核待办，审核结论一经写入不可替换。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqActionReviewRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 事务数据库
	 * @param resourceAuditService 操作审计
	 */
	public JooqActionReviewRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "REVIEW_UNAVAILABLE", "审核服务不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * 发布新版本或停用规则不改变在途审批绑定的版本。
	 * @param actor 动作申请人
	 * @param requestId 动作请求标识
	 * @param actionId 已提交的动作
	 * @return 同一申请人和动作对应的自动化快照，手工动作返回空
	 */
	public Optional<AutomationDefinitionDTO> findAutomation(AuthenticatedIdentity actor, String requestId,
			String actionId) {
		return requireDslContext()
			.fetchOptional(
					"""
							with effect as (
							                select id as run_id, null::text as step_key from ont_automation_run where action_request_id=?
							                union all
							                select run_id,step_key from ont_automation_step where effect_id=? and kind='ACTION'
							            )
							            select h.definition::text,e.step_key from effect e
							            join ont_automation_run r on r.id=e.run_id
							            join ont_automation_rule a on a.id=r.rule_id
							            join ont_automation_release h on h.rule_id=r.rule_id and h.release_no=r.release_no
							            where a.issuer=? and a.subject=?
							            """,
					parseUuid(requestId), parseUuid(requestId), actor.issuer(), actor.subject())
			.map(row -> {
				var rule = JSON.readValue(row.get(0, String.class), AutomationDefinitionDTO.class);
				String key = row.get(1, String.class);
				if (key != null) {
					var step = rule.steps().stream().filter(item -> key.equals(item.key())).findFirst().orElseThrow();
					rule = rule.effect(step, step.bindings());
				}
				if (!actionId.equalsIgnoreCase(rule.actionId()))
					throw new BusinessException(409, "AUTOMATION_VERSION", "动作请求与自动化绑定不一致");
				return rule;
			});
	}

	/**
	 * @param actor 动作申请人
	 * @param requestId 不可变动作请求
	 * @param reviewer 指定审核人
	 * @param name 动作名称
	 * @param summary 安全的变更摘要
	 */
	public void insert(AuthenticatedIdentity actor, String requestId, String reviewer, String name, String summary) {
		requireDslContext().execute("""
				insert into ont_action_review(id,issuer,reviewer,name,summary,creator_id,creator,updater_id,updater)
				values(?,?,?,?,?,?,?,?,?)
				""", parseUuid(requestId), actor.issuer(), reviewer, name, summary, actor.subject(), actor.recordName(),
				actor.subject(), actor.recordName());
		resourceAuditService.record(actor, "ACTION_REVIEW", requestId, "CREATE");
	}

	/**
	 * @param actor 原申请人
	 * @param requestId 待验证的动作请求
	 * @return 服务端决定
	 */
	public String decision(AuthenticatedIdentity actor, String requestId) {
		return requireDslContext()
			.fetchOptional("select status from ont_action_review where id=? and issuer=? and creator_id=?",
					parseUuid(requestId), actor.issuer(), actor.subject())
			.orElseThrow(this::notFound)
			.get(0, String.class);
	}

	/**
	 * @param actor 原申请人
	 * @param requestId 已拒绝的请求
	 * @return 处理人提交的原始意见
	 */
	public String rejectionComment(AuthenticatedIdentity actor, String requestId) {
		return requireDslContext().fetchOptional("""
				select comment from ont_action_review where id=? and issuer=? and creator_id=? and status='REJECTED'
				""", parseUuid(requestId), actor.issuer(), actor.subject())
			.orElseThrow(this::notFound)
			.get(0, String.class);
	}

	/**
	 * @param actor 当前参与人
	 * @param page 页码
	 * @param size 每页条数
	 * @return 当前用户参与的审核和业务结果
	 */
	public AccessPage<ActionReviewDTO> list(AuthenticatedIdentity actor, int page, int size) {
		var db = requireDslContext();
		var count = db.fetchSingle("""
				select count(*) from ont_action_review where issuer=? and (reviewer=? or creator_id=?)
				""", actor.issuer(), actor.subject(), actor.subject()).get(0, Long.class);
		var items = db.fetch("""
				select id,name,coalesce(creator, creator_id) as applicant,status,comment,create_time,summary,
				       reviewer=? and execution_status='PENDING' as can_decide,execution_status,execution_message
				from ont_action_review where issuer=? and (reviewer=? or creator_id=?)
				order by (execution_status='PENDING') desc,create_time desc,id limit ? offset ?
				""", actor.subject(), actor.issuer(), actor.subject(), actor.subject(), size, (page - 1) * size)
			.map(r -> new ActionReviewDTO(r.get("id", UUID.class).toString(), r.get("name", String.class),
					r.get("applicant", String.class), r.get("status", String.class), r.get("comment", String.class),
					r.get("create_time", OffsetDateTime.class).toInstant(), r.get("summary", String.class),
					r.get("can_decide", Boolean.class), r.get("execution_status", String.class),
					r.get("execution_message", String.class)));
		return new AccessPage<>(items, count);
	}

	/**
	 * 重放必须使用同一结论和意见，不能重新指定申请人或替换参数。
	 * @param actor 当前审核人
	 * @param requestId 申请标识
	 * @param status 审核决定
	 * @param comment 意见
	 * @return 绑定的发起人与执行状态
	 */
	public ReviewDecisionDTO decide(AuthenticatedIdentity actor, String requestId, String status, String comment) {
		var db = requireDslContext();
		var id = parseUuid(requestId);
		var row = db.fetchOptional("""
				select creator_id,creator,status,comment,execution_status from ont_action_review
				where id=? and issuer=? and reviewer=? and creator_id<>? for update
				""", id, actor.issuer(), actor.subject(), actor.subject()).orElseThrow(this::notFound);
		if ("PENDING".equals(row.get("status"))) {
			db.execute(
					"""
							update ont_action_review set status=?,comment=?,decided_at=now(),updater_id=?,updater=?,update_time=now()
							where id=?
							""",
					status, comment, actor.subject(), actor.recordName(), id);
			resourceAuditService.record(actor, "ACTION_REVIEW", requestId, "UPDATE");
		}
		else if (!status.equals(row.get("status")) || !comment.equals(row.get("comment"))) {
			throw new BusinessException(409, "REVIEW_CONFLICT", "已有审核结论，请刷新后查看");
		}
		var applicant = new AuthenticatedIdentity(actor.issuer(), row.get("creator_id", String.class),
				row.get("creator", String.class));
		return new ReviewDecisionDTO(applicant, row.get("execution_status", String.class));
	}

	/**
	 * @param actor 审核人
	 * @param requestId 唯一申请
	 * @param message 可展示的执行提示
	 * @param status 动作侧实际执行结论
	 */
	public void complete(AuthenticatedIdentity actor, String requestId, String status, String message) {
		requireDslContext().execute(
				"""
						update ont_action_review set execution_status=?,execution_message=?,update_time=now() where id=? and issuer=?
						  and reviewer=? and execution_status='PENDING' and status<>'PENDING'
						""",
				status, message, parseUuid(requestId), actor.issuer(), actor.subject());
	}

	/**
	 * @return 对无权和不存在的申请采用相同提示
	 */
	private BusinessException notFound() {
		return new BusinessException(404, "REVIEW_NOT_FOUND", "未找到可处理的审核申请");
	}

}
