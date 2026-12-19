package io.ontoaxis.aip.repository.impl;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.aip.dto.AgentEvalCaseDTO;
import io.ontoaxis.aip.dto.AgentEvalDTO;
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
 * 每个个人助手仅有一个评估集。保存和完成评估时短暂锁定助手，在模型调用期间不持锁。 历史记录仅保留检查状态、步骤种类与指标，不复制问题、回答和调用参数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAgentEvalRepository extends AbstractJooqRepository {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqAgentEvalRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	private static final int HISTORY_LIMIT = 20;

	private static final String OWNER = """
			where a.issuer=? and a.subject=? and a.id=? and a.deleted_at is null and a.release_no>0
			""";

	private final JooqAgentRepository jooqAgentRepository;

	private final ResourceAuditService resourceAuditService;

	private final JooqEvalHistoryRepository history;

	/**
	 * @param context 业务数据库
	 * @param jooqAgentRepository 本人助手及只读函数启用状态
	 * @param history 评估历史查询
	 * @param resourceAuditService 事务成功后的资源变更审计
	 */
	public JooqAgentEvalRepository(Optional<DSLContext> context, JooqAgentRepository jooqAgentRepository,
			ResourceAuditService resourceAuditService, JooqEvalHistoryRepository history) {
		super(context, () -> new BusinessException(503, "AGENT_EVAL_STORAGE", "助手评估存储暂不可用"));
		this.jooqAgentRepository = jooqAgentRepository;
		this.resourceAuditService = resourceAuditService;
		this.history = history;
	}

	/**
	 * @param actor 评估集所属助手的负责人
	 * @param id 助手标识
	 * @return 评估集及其近期运行信息，尚未保存时版本为零
	 */
	public AgentEvalDTO loadAgentEvaluation(AuthenticatedIdentity actor, String id) {
		var db = requireDslContext();
		var key = parseUuid(id);
		var row = db.fetchOne("""
				select e.version,e.name,e.cases::text as cases,e.creator_id,e.creator,e.create_time,
				       e.updater_id,e.updater,e.update_time
				from ont_aip_agent a left join ont_aip_agent_eval e on e.agent_id=a.id
				""" + OWNER, actor.issuer(), actor.subject(), key);
		if (row == null)
			throw new BusinessException(404, "AGENT_MISSING", "已发布助手不存在或不可访问");
		if (row.get("version") == null)
			return new AgentEvalDTO(0, "", List.of(), List.of());
		var runs = this.history.history(actor, id, false, "", 1, HISTORY_LIMIT).items();
		var cases = JSON.readValue(row.get("cases", String.class), AgentEvalCaseDTO[].class);
		return new AgentEvalDTO(row.get("version", Long.class), row.get("name", String.class), List.of(cases), runs,
				recordAudit(row));
	}

	/**
	 * @param actor 当前负责人
	 * @param id 助手标识
	 * @param version 预期的当前评估集版本，首次创建为零
	 * @param name 评估集名称
	 * @param cases 本次完整用例
	 */
	public void save(AuthenticatedIdentity actor, String id, long version, String name, List<AgentEvalCaseDTO> cases) {
		var db = requireDslContext();
		var key = parseUuid(id);
		String json = JSON.writeValueAsString(cases);
		if (name.indexOf(0) >= 0 || json.contains("\\u0000"))
			throw new BusinessException(422, "AGENT_EVAL_INVALID", "评估集包含无效字符");
		this.jooqAgentRepository.reserve(actor, id, true);
		int changed;
		if (version == 0) {
			changed = db.execute("""
					insert into ont_aip_agent_eval(agent_id,version,name,cases,creator_id,creator,updater_id,updater)
					select a.id,1,?,?::jsonb,?,?,?,? from ont_aip_agent a
					""" + OWNER + " on conflict (agent_id) do nothing", name, json, actor.subject(), actor.recordName(),
					actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), key);
		}
		else {
			changed = db.execute("""
					update ont_aip_agent_eval set version=version+1,name=?,cases=?::jsonb,updater_id=?,updater=?,
					    update_time=clock_timestamp() where agent_id=? and version=?
					""", name, json, actor.subject(), actor.recordName(), key, version);
		}
		requireChange(changed, id, version);
		this.resourceAuditService.record(actor, "AIP_AGENT_EVAL", id, version == 0 ? "CREATE" : "UPDATE");
	}

	/**
	 * 按启动时版本保存结果，防止外部调用期间更改的评估集被错误关联到旧度量。
	 * @param actor 运行发起人
	 * @param id 助手标识
	 * @param run 已完成的单次评估
	 */
	public void append(AuthenticatedIdentity actor, String id, AgentEvalRunDTO run) {
		var db = requireDslContext();
		var key = parseUuid(id);
		this.jooqAgentRepository.reserve(actor, id, true);
		if (this.jooqAgentRepository.functionEpoch(actor, id, run.release()) == 0)
			throw new BusinessException(409, "AGENT_FUNCTION_DISABLED", "该发布版本已停用函数调用");
		// 迭代和单例运行的结果数量与用例数不同，以原修订和用例序号核对。
		int changed = db.execute(
				"""
						insert into ont_aip_agent_eval_run(id,agent_id,version,release_no,started_at,price_per_call,full_suite,results,
						    creator_id,creator)
						select ?::uuid,agent_id,version,?::bigint,?::timestamptz,?::numeric,?::boolean,?::jsonb,?,? from ont_aip_agent_eval
						where agent_id=? and version=? and jsonb_array_length(cases)>=?
						on conflict (id) do nothing
						""",
				parseUuid(run.id()), run.release(), run.startedAt().atOffset(ZoneOffset.UTC), run.pricePerCall(),
				run.fullSuite(), JSON.writeValueAsString(run.results()), actor.subject(), actor.recordName(), key,
				run.version(), run.results().stream().mapToInt(AgentEvalResultDTO::caseNumber).max().orElseThrow());
		requireChange(changed, id, run.version());
		this.resourceAuditService.record(actor, "AIP_AGENT_EVAL_RUN", run.id(), "CREATE");
	}

	/**
	 * 版本不符时停止，避免把结果附加到一套不同的用例。
	 * @param changed 实际写入条数
	 * @param id 助手标识
	 * @param version 调用方确认的评估集版本
	 * @throws BusinessException 版本冲突或记录已不可用
	 */
	private void requireChange(int changed, String id, long version) {
		if (changed == 1)
			return;
		LOG.warn("助手评估写入冲突 agent={} version={}", id, version);
		throw new BusinessException(409, "AGENT_EVAL_CONFLICT", "助手发布状态、评估集版本或运行状态已变化，请刷新后重试");
	}

}
