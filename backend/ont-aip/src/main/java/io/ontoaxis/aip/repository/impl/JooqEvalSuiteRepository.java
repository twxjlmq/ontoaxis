package io.ontoaxis.aip.repository.impl;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.aip.dto.EvalSuiteDTO;
import io.ontoaxis.aip.dto.EvalSuiteDefinitionDTO;
import io.ontoaxis.aip.dto.EvalSuiteResultDTO;
import io.ontoaxis.aip.dto.EvalSuiteRunDTO;
import io.ontoaxis.aip.dto.EvalSuiteSummaryDTO;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.json.JsonMapper;

/**
 * 多目标套件以个人身份归属。查询先过滤目标类型授权，历史独立检查运行当时的目标。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqEvalSuiteRepository extends AbstractJooqRepository {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqEvalSuiteRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	private static final String OWNER = " where issuer=? and subject=? and deleted_at is null ";

	static final String VISIBLE = OWNER
			+ " and (? or (not (definition->'targets' @> '[{\"kind\":\"LOGIC\"}]'::jsonb) and not jsonb_path_exists(definition,'$.cases[*].scenario.preparation ? (@.type() == \"object\")'))) ";

	private static final String AUDIT = "creator_id,creator,create_time,updater_id,updater,update_time";

	private final ResourceAuditService audit;

	/**
	 * @param context 数据库上下文
	 * @param audit 资源变更审计
	 */
	public JooqEvalSuiteRepository(Optional<DSLContext> context, ResourceAuditService audit) {
		super(context, () -> new BusinessException(503, "EVAL_SUITE_STORAGE", "评估套件存储暂不可用"));
		this.audit = audit;
	}

	/**
	 * @param actor 套件负责人
	 * @param logic 是否可以查看 Logic
	 * @param keyword 名称片段
	 * @param page 页码
	 * @param size 每页数量
	 * @return 仅包含汇总数的目录页
	 */
	public AccessPage<EvalSuiteSummaryDTO> list(AuthenticatedIdentity actor, boolean logic, String keyword, int page,
			int size) {
		var db = requireDslContext();
		String from = " from ont_aip_eval_suite " + VISIBLE + " and strpos(lower(definition->>'name'),lower(?))>0 ";
		var total = db.fetchSingle("select count(*)" + from, actor.issuer(), actor.subject(), logic, keyword)
			.get(0, Long.class);
		var rows = db.fetch("""
				select id,version,definition->>'name' as name,jsonb_array_length(definition->'targets') as targets,
				jsonb_array_length(definition->'cases') as cases,jsonb_array_length(definition->'metrics') as metrics,
				""" + AUDIT + from + " order by update_time desc,id desc limit ? offset ?", actor.issuer(),
				actor.subject(), logic, keyword, size, (page - 1L) * size)
			.map(r -> new EvalSuiteSummaryDTO(r.get("id", String.class), r.get("name", String.class),
					r.get("version", Long.class), r.get("targets", Integer.class), r.get("cases", Integer.class),
					r.get("metrics", Integer.class), r.get("update_time", OffsetDateTime.class).toInstant(),
					recordAudit(r)));
		return new AccessPage<>(rows, total);
	}

	/**
	 * @param actor 套件负责人
	 * @param id 套件标识
	 * @param logic 是否可以查看 Logic
	 * @param lock 提交变更时短暂锁定当前修订
	 * @return 可见定义
	 */
	public EvalSuiteDTO loadEvaluationSuite(AuthenticatedIdentity actor, String id, boolean logic, boolean lock) {
		var row = requireDslContext().fetchOne(
				"select version,definition::text as definition," + AUDIT + " from ont_aip_eval_suite " + VISIBLE
						+ " and id=?" + (lock ? " for update" : ""),
				actor.issuer(), actor.subject(), logic, parseUuid(id));
		if (row == null)
			throw new BusinessException(404, "EVAL_SUITE_MISSING", "套件不存在或不可访问");
		return new EvalSuiteDTO(id, row.get("version", Long.class),
				JSON.readValue(row.get("definition", String.class), EvalSuiteDefinitionDTO.class), recordAudit(row));
	}

	/**
	 * @param actor 当前操作人
	 * @param id 新建时由服务端分配的标识或已锁定套件
	 * @param version 原修订号
	 * @param definition 完整定义，移除时为空
	 */
	public void save(AuthenticatedIdentity actor, String id, long version, EvalSuiteDefinitionDTO definition) {
		var db = requireDslContext();
		var key = parseUuid(id);
		String json = definition == null ? null : JSON.writeValueAsString(definition);
		if (json != null && (json.contains("\\u0000") || json.length() > 256000))
			throw new BusinessException(422, "EVAL_SUITE_SIZE", "请检查套件字符或缩减测试样本");
		if (version == 0) {
			db.execute(
					"""
							insert into ont_aip_eval_suite(id,issuer,subject,version,definition,creator_id,creator,updater_id,updater)
							values (?,?,?,1,?::jsonb,?,?,?,?)
							""",
					key, actor.issuer(), actor.subject(), json, actor.subject(), actor.recordName(), actor.subject(),
					actor.recordName());
		}
		else {
			int changed = db.execute(
					"""
							update ont_aip_eval_suite set definition=coalesce(?::jsonb,definition),deleted_at=case when ? then clock_timestamp() else null end,
							version=version+1,updater_id=?,updater=?,update_time=clock_timestamp()
							"""
							+ OWNER + " and id=? and version=?",
					json, definition == null, actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), key,
					version);
			if (changed != 1)
				throw new BusinessException(409, "EVAL_SUITE_STALE", "评估套件已修改，请刷新后重试");
		}
		String operation = version == 0 ? "CREATE" : definition == null ? "DELETE" : "UPDATE";
		this.audit.record(actor, "AIP_EVAL_SUITE", id, operation);
		LOG.debug("评估套件已写入 suite={} operation={} version={}", id, operation, version + 1);
	}

	/**
	 * @param actor 运行人
	 * @param suite 已锁定且核对过修订的套件
	 * @param started 开始时间
	 * @param fullSuite 是否选择全部目标且运行整套用例
	 * @param results 无正文的各次执行结果
	 * @return 运行摘要
	 */
	public EvalSuiteRunDTO append(AuthenticatedIdentity actor, EvalSuiteDTO suite, Instant started,
			List<EvalSuiteResultDTO> results, boolean fullSuite) {
		String id = UUID.randomUUID().toString();
		var row = requireDslContext().fetchSingle("""
				insert into ont_aip_eval_suite_run(id,suite_id,version,started_at,results,creator_id,creator,full_suite)
				values (?::uuid,?::uuid,?::bigint,?::timestamptz,?::jsonb,?,?,?)
				returning id,version,started_at,creator_id,creator,create_time
				""", parseUuid(id), parseUuid(suite.id()), suite.version(), started.atOffset(ZoneOffset.UTC),
				JSON.writeValueAsString(results), actor.subject(), actor.recordName(), fullSuite);
		this.audit.record(actor, "AIP_EVAL_SUITE_RUN", id, "CREATE");
		return mapSuiteRun(row, results);
	}

	/**
	 * @param id 当前快照中已通过归属检查的套件
	 * @param logic 是否可读历史中的 Logic 目标
	 * @param page 页码
	 * @param size 每页记录数
	 * @param runId 可选运行标识
	 * @return 目标版本及联合判定明细
	 */
	public AccessPage<EvalSuiteRunDTO> history(String id, boolean logic, int page, int size, String runId) {
		var db = requireDslContext();
		var key = parseUuid(id);
		String scope = " from ont_aip_eval_suite_run where suite_id=? and (? or (not (results @> '[{\"target\":{\"kind\":\"LOGIC\"}}]'::jsonb) and not jsonb_path_exists(results,'$[*].preparationId ? (@.type() == \"string\")'))) ";
		var run = runId.isEmpty() ? null : parseUuid(runId);
		scope += " and (?::uuid is null or id=?::uuid) ";
		var total = db.fetchSingle("select count(*)" + scope, key, logic, run, run).get(0, Long.class);
		var rows = db
			.fetch("select id,version,started_at,creator_id,creator,create_time,results::text as results" + scope
					+ " order by started_at desc,id desc limit ? offset ?", key, logic, run, run, size,
					(page - 1L) * size)
			.map(r -> mapSuiteRun(r,
					List.of(JSON.readValue(r.get("results", String.class), EvalSuiteResultDTO[].class))));
		return new AccessPage<>(rows, total);
	}

	private EvalSuiteRunDTO mapSuiteRun(Record row, List<EvalSuiteResultDTO> results) {
		return new EvalSuiteRunDTO(row.get("id", String.class), row.get("version", Long.class),
				row.get("started_at", OffsetDateTime.class).toInstant(), results, creationAudit(row));
	}

}
