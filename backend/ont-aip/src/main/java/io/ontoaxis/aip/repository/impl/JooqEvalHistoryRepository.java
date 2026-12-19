package io.ontoaxis.aip.repository.impl;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.aip.dto.AgentEvalResultDTO;
import io.ontoaxis.aip.dto.AgentEvalRunDTO;
import io.ontoaxis.aip.dto.EvalParameterDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 返回评估指标、实验模型引用和候选序号，不读取用例或指令正文。查询范围与所属资源绑定后再排序和分页。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqEvalHistoryRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String LOGIC = " from ont_aip_logic a join ont_aip_logic_eval_run r on r.logic_id=a.id ";

	private static final String AGENT = " from ont_aip_agent a join ont_aip_agent_eval_run r on r.agent_id=a.id ";

	private static final String SCOPE = " where a.issuer=? and a.subject=? and a.id=? and a.deleted_at is null and a.release_no>0 ";

	private static final String SUMMARY = """
			select r.id,r.version,r.release_no,r.started_at,r.price_per_call,r.full_suite,r.results::text as results,
			    r.creator_id,r.creator,r.create_time
			""";

	/**
	 * @param context 业务数据库
	 */
	public JooqEvalHistoryRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "EVAL_HISTORY_STORAGE", "评估历史暂不可用"));
	}

	/**
	 * @param actor 当前主体
	 * @param id 目标资源
	 * @param logic 由服务端路由选择函数或助手
	 * @param runId 从血缘定位具体运行，留空按时间倒序读取
	 * @param page 页码
	 * @param size 每页上限
	 * @return 按授权范围查询的执行记录
	 */
	public AccessPage<AgentEvalRunDTO> history(AuthenticatedIdentity actor, String id, boolean logic, String runId,
			int page, int size) {
		var db = requireDslContext();
		var key = parseUuid(id);
		var selected = runId.isEmpty() ? null : parseUuid(runId);
		String scope = (logic ? LOGIC : AGENT) + SCOPE + " and (?::uuid is null or r.id=?::uuid) ";
		long total = db.fetchSingle("select count(*)" + scope, actor.issuer(), actor.subject(), key, selected, selected)
			.get(0, Long.class);
		String variant = logic ? ",r.experiment_id,r.variant,r.experiment_parameters::text as parameters "
				: ",null::uuid as experiment_id,null::text as variant,'[]'::text as parameters ";
		var runs = db
			.fetch(SUMMARY + variant + scope + " order by r.started_at desc,r.id desc limit ? offset ?", actor.issuer(),
					actor.subject(), key, selected, selected, size, (page - 1L) * size)
			.map(this::mapAgentEvalRun);
		return new AccessPage<>(runs, total);
	}

	private AgentEvalRunDTO mapAgentEvalRun(Record row) {
		var results = JSON.readValue(row.get("results", String.class), AgentEvalResultDTO[].class);
		return new AgentEvalRunDTO(row.get("id", String.class), row.get("version", Long.class),
				row.get("release_no", Long.class), row.get("started_at", OffsetDateTime.class).toInstant(),
				row.get("price_per_call", BigDecimal.class), List.of(results), row.get("full_suite", Boolean.class),
				row.get("experiment_id", String.class), row.get("variant", String.class),
				List.of(JSON.readValue(row.get("parameters", String.class), EvalParameterDTO[].class)),
				creationAudit(row));
	}

}
