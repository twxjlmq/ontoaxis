package io.ontoaxis.automation.repository.impl;

import java.util.List;
import io.ontoaxis.automation.dto.AutomationStepRunDTO;
import tools.jackson.databind.json.JsonMapper;
import java.util.Optional;
import java.util.Set;
import io.ontoaxis.automation.dto.AutomationRunDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;

/**
 * 负责人范围在历史查询、计数和状态转换前生效。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAutomationRunRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String COLUMNS = """
			select r.id,r.rule_id,r.release_no,r.event_id,r.event_version,r.kind,r.status,r.message,r.attempts,
			    r.function_status,r.action_status,r.notification_status,r.creator_id,r.creator,r.create_time,
			    r.updater_id,r.updater,r.update_time,
			         (select jsonb_agg(jsonb_build_object('position',s.position_no,'name',s.name,'kind',s.kind,
			             'status',s.status,'message',s.message) order by s.position_no)::text from ont_automation_step s
			             where s.run_id=r.id) as steps
			""";

	private static final String SCOPE = """
			from ont_automation_run r join ont_automation_rule a on a.id=r.rule_id
			where a.issuer=? and a.subject=? and a.id=? and a.deleted_at is null
			""";

	/**
	 * @param context 参加应用事务的数据库上下文
	 */
	public JooqAutomationRunRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "AUTOMATION_UNAVAILABLE", "自动化存储不可用"));
	}

	/**
	 * @return 按触发时间倒序的运行摘要及总数
	 */
	public AccessPage<AutomationRunDTO> list(AuthenticatedIdentity actor, String id, String status, int page, int size,
			Set<String> sources) {
		var db = this.requireDslContext();
		String scope = SCOPE
				+ " and (?='' or r.status=?) and (r.kind='TIME' or (? and r.kind in ('PUBLISH','QUALITY')) or (? and r.kind not in ('PUBLISH','QUALITY','TIME'))) ";
		if (!sources.contains("SET"))
			scope += """
					and not exists(select 1 from ont_automation_release h
					    where h.rule_id=r.rule_id and h.release_no=r.release_no and h.definition->'schedule'->>'setId'<>'')
					""";
		boolean datasets = sources.contains("DATASET");
		boolean objects = sources.contains("OBJECT");
		var key = this.parseUuid(id);
		long total = db
			.fetchSingle("select count(*) " + scope, actor.issuer(), actor.subject(), key, status, status, datasets,
					objects)
			.get(0, Long.class);
		List<AutomationRunDTO> items = db
			.fetch(COLUMNS + scope + " order by r.create_time desc,r.id limit ? offset ?", actor.issuer(),
					actor.subject(), key, status, status, datasets, objects, size, (page - 1L) * size)
			.map(JooqAutomationRunRepository::map);
		return new AccessPage<>(items, total);
	}

	/**
	 * @return 当前可访问的指定运行
	 */
	public AutomationRunDTO find(AuthenticatedIdentity actor, String id, String runId) {
		return this.requireDslContext()
			.fetchOptional(COLUMNS + SCOPE + " and r.id=?", actor.issuer(), actor.subject(), this.parseUuid(id),
					this.parseUuid(runId))
			.map(JooqAutomationRunRepository::map)
			.orElseThrow(() -> new BusinessException(404, "AUTOMATION_RUN_MISSING", "运行记录不存在"));
	}

	/** 只重置连续失败数，不重置已完成步骤或租约代数。 */
	public void retry(AuthenticatedIdentity actor, String id, String runId, int attempts) {
		int changed = this.requireDslContext()
			.execute("""
					update ont_automation_run r set status='QUEUED',failures=0,message='人工重试',ready_at=now(),
					    updater_id=?,updater=?,update_time=now()
					from ont_automation_rule a where a.id=r.rule_id and a.id=? and a.issuer=? and a.subject=?
					  and r.id=? and r.status='DEAD' and r.attempts=? and r.action_status<>'REJECTED'
					""", actor.subject(), actor.recordName(), this.parseUuid(id), actor.issuer(), actor.subject(),
					this.parseUuid(runId), attempts);
		if (changed != 1)
			throw new BusinessException(409, "AUTOMATION_STATE", "仅可重试未被拒绝的死信");
	}

	/**
	 * @return 运行摘要，不返回事件属性
	 */
	static AutomationRunDTO map(Record row) {
		return new AutomationRunDTO(row.get("id", String.class), row.get("rule_id", String.class),
				row.get("release_no", Long.class), row.get("event_id", String.class),
				row.get("event_version", Long.class), row.get("kind", String.class), row.get("status", String.class),
				row.get("message", String.class), row.get("attempts", Integer.class),
				row.get("function_status", String.class), row.get("action_status", String.class),
				row.get("notification_status", String.class), recordAudit(row),
				row.field("steps") == null || row.get("steps") == null ? List.of()
						: List.of(JSON.readValue(row.get("steps", String.class), AutomationStepRunDTO[].class)));
	}

}
