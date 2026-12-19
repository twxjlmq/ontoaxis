package io.ontoaxis.aip.repository.impl;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.aip.dto.AiLogicEvalCaseDTO;
import io.ontoaxis.aip.dto.AiLogicEvalDTO;
import io.ontoaxis.aip.dto.AgentEvalResultDTO;
import io.ontoaxis.aip.dto.AgentEvalRunDTO;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import org.jooq.DSLContext;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 每个个人 AI 函数仅有一个评估集。保存和完成评估时短暂锁定AI 函数，在模型调用期间不持锁。 历史记录仅保留检查状态、步骤种类与指标，不复制问题、回答和调用参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAiLogicEvalRepository extends AbstractJooqRepository {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqAiLogicEvalRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	private static final int HISTORY_LIMIT = 20;

	private static final String OWNER = """
			where a.issuer=? and a.subject=? and a.id=? and a.deleted_at is null and a.release_no>0
			""";

	private final ResourceAuditService resourceAuditService;

	private final JooqEvalHistoryRepository history;

	/**
	 * @param context 业务数据库
	 * @param history 评估历史查询
	 * @param resourceAuditService 事务成功后的资源变更审计
	 */
	public JooqAiLogicEvalRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService,
			JooqEvalHistoryRepository history) {
		super(context, () -> new BusinessException(503, "AI_LOGIC_EVAL_STORAGE", "AI 函数评估存储暂不可用"));

		this.resourceAuditService = resourceAuditService;
		this.history = history;
	}

	/**
	 * @param actor 评估集所属AI 函数的负责人
	 * @param id AI 函数标识
	 * @return 评估集及其近期运行信息，尚未保存时版本为零
	 */
	public AiLogicEvalDTO loadLogicEvaluation(AuthenticatedIdentity actor, String id) {
		var db = requireDslContext();
		var key = parseUuid(id);
		var row = db.fetchOne("""
				select e.version,e.release_no,e.name,e.cases::text as cases,e.creator_id,e.creator,e.create_time,
				       e.updater_id,e.updater,e.update_time
				from ont_aip_logic a left join ont_aip_logic_eval e on e.logic_id=a.id
				""" + OWNER, actor.issuer(), actor.subject(), key);
		if (row == null)
			throw new BusinessException(404, "AI_LOGIC_MISSING", "已发布AI 函数不存在或不可访问");
		if (row.get("version") == null)
			return new AiLogicEvalDTO(0, 0, "", List.of(), List.of());
		var runs = this.history.history(actor, id, true, "", 1, HISTORY_LIMIT).items();
		var cases = JSON.readValue(row.get("cases", String.class), AiLogicEvalCaseDTO[].class);
		return new AiLogicEvalDTO(row.get("version", Long.class), row.get("release_no", Long.class),
				row.get("name", String.class), List.of(cases), runs, recordAudit(row));
	}

	/**
	 * @param actor 当前负责人
	 * @param id AI 函数标识
	 * @param version 预期的当前评估集版本，首次创建为零
	 * @param release 校验输入时的正式修订
	 * @param name 评估集名称
	 * @param cases 本次完整用例
	 */
	public void save(AuthenticatedIdentity actor, String id, long version, long release, String name,
			List<AiLogicEvalCaseDTO> cases) {
		var db = requireDslContext();
		var key = parseUuid(id);
		String json = JSON.writeValueAsString(cases);
		if (name.indexOf(0) >= 0 || json.contains("\\u0000"))
			throw new BusinessException(422, "AI_LOGIC_EVAL_INVALID", "评估集包含无效字符");
		lock(actor, id, release);
		int changed;
		if (version == 0) {
			changed = db.execute(
					"""
							insert into ont_aip_logic_eval(logic_id,version,release_no,name,cases,creator_id,creator,updater_id,updater)
							select a.id,1,?::bigint,?,?::jsonb,?,?,?,? from ont_aip_logic a
							"""
							+ OWNER + " on conflict (logic_id) do nothing",
					release, name, json, actor.subject(), actor.recordName(), actor.subject(), actor.recordName(),
					actor.issuer(), actor.subject(), key);
		}
		else {
			changed = db.execute(
					"""
							update ont_aip_logic_eval set version=version+1,release_no=?,name=?,cases=?::jsonb,updater_id=?,updater=?,
							    update_time=clock_timestamp() where logic_id=? and version=?
							""",
					release, name, json, actor.subject(), actor.recordName(), key, version);
		}
		requireChange(changed, id, version);
		this.resourceAuditService.record(actor, "AIP_LOGIC_EVAL", id, version == 0 ? "CREATE" : "UPDATE");
	}

	/**
	 * 按启动时版本保存结果，防止外部调用期间更改的评估集被错误关联到旧度量。
	 * @param actor 运行发起人
	 * @param id AI 函数标识
	 * @param run 已完成的单次评估
	 */
	public void append(AuthenticatedIdentity actor, String id, AgentEvalRunDTO run) {
		var db = requireDslContext();
		var key = parseUuid(id);
		lock(actor, id, run.release());
		// 迭代和单例运行的结果数量与用例数不同，以原修订和用例序号核对。
		int changed = db.execute(
				"""
						insert into ont_aip_logic_eval_run(id,logic_id,version,release_no,started_at,price_per_call,full_suite,experiment_id,variant,experiment_parameters,results,
						    creator_id,creator)
						select ?::uuid,logic_id,version,?::bigint,?::timestamptz,?::numeric,?::boolean,?::uuid,?::varchar,?::jsonb,?::jsonb,?,? from ont_aip_logic_eval
						where logic_id=? and version=? and jsonb_array_length(cases)>=?
						on conflict (id) do nothing
						""",
				parseUuid(run.id()), run.release(), run.startedAt().atOffset(ZoneOffset.UTC), run.pricePerCall(),
				run.fullSuite(), run.experimentId(), run.variant(), JSON.writeValueAsString(run.parameters()),
				JSON.writeValueAsString(run.results()), actor.subject(), actor.recordName(), key, run.version(),
				run.results().stream().mapToInt(AgentEvalResultDTO::caseNumber).max().orElseThrow());
		requireChange(changed, id, run.version());
		this.resourceAuditService.record(actor, "AIP_LOGIC_EVAL_RUN", run.id(), "CREATE");
	}

	/**
	 * 版本不符时停止，避免把结果附加到一套不同的用例。
	 * @param changed 实际写入条数
	 * @param id AI 函数标识
	 * @param version 调用方确认的评估集版本
	 * @throws BusinessException 版本冲突或记录已不可用
	 */
	private void requireChange(int changed, String id, long version) {
		if (changed == 1)
			return;
		LOG.warn("AI 函数评估写入冲突 logic={} version={}", id, version);
		throw new BusinessException(409, "AI_LOGIC_EVAL_CONFLICT", "AI 函数发布状态、评估集版本或运行状态已变化，请刷新后重试");
	}

	/** 只在保存或写回结果时与函数删除互斥，校验所用修订已经发布。 */
	private void lock(AuthenticatedIdentity actor, String id, long release) {
		var row = requireDslContext().fetchOne("""
				select a.id from ont_aip_logic a join ont_aip_logic_revision v on v.logic_id=a.id
				""" + OWNER + " and v.version=? and v.published_at is not null for update of a", actor.issuer(),
				actor.subject(), parseUuid(id), release);
		if (row == null)
			throw new BusinessException(404, "AI_LOGIC_MISSING", "正式版本不存在或不可访问");
	}

}
