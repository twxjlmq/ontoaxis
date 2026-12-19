package io.ontoaxis.pipeline.repository.impl;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.pipeline.dto.FlowDetailDTO;
import io.ontoaxis.pipeline.dto.FlowFaultDTO;
import io.ontoaxis.pipeline.dto.FlowInputDTO;
import io.ontoaxis.pipeline.dto.FlowIssueDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.ontoaxis.pipeline.dto.FlowSummaryDTO;
import io.ontoaxis.pipeline.dto.PublishedFlowDTO;
import io.ontoaxis.pipeline.dto.SaveFlowDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 管道元数据使用固定的参数化语句。归属、删除与版本约束在读写 SQL 中生效。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqFlowRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String OWNER = """
			 from ont_pipeline_flow where issuer=? and subject=? and not deleted
			 and (strpos(lower(name),lower(?))>0 or strpos(lower(description),lower(?))>0)
			""";

	private static final String ISSUES = """
			 from ont_pipeline_issue i join ont_pipeline_run r on i.run_id=r.id
			 join ont_pipeline_flow f on r.flow_id=f.id
			 where f.issuer=? and f.subject=? and f.id=? and not f.deleted
			""";

	private static final String COLUMNS = """
			 select i.id,r.release_no,i.node_id,i.reason,i.run_id,r.started_at,r.creator_id,r.creator,r.create_time
			""";

	private final ResourceAuditService audit;

	/**
	 * @param dslContext 可缺省的本地事务上下文
	 */
	public JooqFlowRepository(Optional<DSLContext> dslContext, ResourceAuditService audit) {
		super(dslContext, () -> new BusinessException(503, "FLOW_UNAVAILABLE", "管道存储不可用"));
		this.audit = audit;
	}

	/** 查询本人未删除管道，不加载规则图。 */
	public AccessPage<FlowSummaryDTO> list(AuthenticatedIdentity actor, String query, int page, int size) {
		DSLContext db = requireDslContext();
		long total = db.fetchSingle("select count(*) " + OWNER, actor.issuer(), actor.subject(), query, query)
			.get(0, Long.class);
		List<FlowSummaryDTO> items = db
			.fetch("""
					 select id,name,description,version,published_version,update_time,creator_id,creator,create_time,updater_id,updater
					"""
					+ OWNER + " order by update_time desc,id limit ? offset ?", actor.issuer(), actor.subject(), query,
					query, size, (page - 1) * size)
			.map(r -> new FlowSummaryDTO(r.get("id", String.class), r.get("name", String.class),
					r.get("description", String.class), r.get("version", Long.class),
					r.get("published_version", Long.class), recordAudit(r)));
		return new AccessPage<>(items, total);
	}

	/** 加载当前规则图，按负责人约束不可见时返回 404。 */
	public FlowDetailDTO draft(AuthenticatedIdentity actor, String id) {
		return mapFlowDetail(requireDslContext().fetchOne("""
				 select id,name,description,version,published_version,update_time,
				   creator_id,creator,create_time,updater_id,updater,nodes
				 from ont_pipeline_flow where issuer=? and subject=? and id=? and not deleted
				""", actor.issuer(), actor.subject(), parseUuid(id)), false);
	}

	/** 已部署的版本保留给下游引用，不随规则图删除失效。 */
	public PublishedFlowDTO published(AuthenticatedIdentity actor, String id, long release) {
		return deployment(actor, id, release, true);
	}

	/** 管道页面仅能查询未删除管道的部署。 */
	public PublishedFlowDTO visibleDeployment(AuthenticatedIdentity actor, String id, long release) {
		return deployment(actor, id, release, false);
	}

	private PublishedFlowDTO deployment(AuthenticatedIdentity actor, String id, long release, boolean fixedReference) {
		Record row = requireDslContext().fetchOne(
				"""
						 select f.id,p.name,p.description,f.version,p.release_no as published_version,
						 p.nodes,p.inputs,p.creator_id,p.creator,p.create_time from ont_pipeline_flow f
						 join ont_pipeline_release p on p.flow_id=f.id where f.issuer=? and f.subject=? and f.id=? and p.release_no=? and (? or not f.deleted)
						""",
				actor.issuer(), actor.subject(), parseUuid(id), release, fixedReference);
		return new PublishedFlowDTO(mapFlowDetail(row, true),
				List.of(JSON.readValue(row.get("inputs", String.class), FlowInputDTO[].class)));
	}

	private static Instant instant(Record row, String column) {
		return row.get(column, OffsetDateTime.class).toInstant();
	}

	private static FlowDetailDTO mapFlowDetail(Record row, boolean deployment) {
		if (row == null)
			throw new BusinessException(404, "FLOW_MISSING", "管道或版本不存在");
		return new FlowDetailDTO(row.get("id", String.class), row.get("name", String.class),
				row.get("description", String.class), row.get("version", Long.class),
				row.get("published_version", Long.class),
				List.of(JSON.readValue(row.get("nodes", String.class), FlowNodeDTO[].class)),
				deployment ? creationAudit(row) : recordAudit(row));
	}

	/** 新建管道，版本从零开始。 */
	public String insert(AuthenticatedIdentity actor, SaveFlowDTO body) {
		UUID id = UUID.randomUUID();
		requireDslContext().execute(
				"""
						 insert into ont_pipeline_flow(id,issuer,subject,name,description,nodes,creator_id,creator,updater_id,updater)
						 values (?,?,?,?,?,cast(? as jsonb),?,?,?,?)
						""",
				id, actor.issuer(), actor.subject(), body.name().strip(), body.description(),
				JSON.writeValueAsString(body.nodes()), actor.subject(), actor.recordName(), actor.subject(),
				actor.recordName());
		this.audit.record(actor, "PIPELINE_FLOW", id.toString(), "CREATE");
		return id.toString();
	}

	/** 拒绝过期页面覆盖规则图。 */
	public void update(AuthenticatedIdentity actor, String id, SaveFlowDTO body) {
		changed(requireDslContext().execute(
				"""
						 update ont_pipeline_flow set name=?,description=?,nodes=cast(? as jsonb),version=version+1,update_time=now(),
						   updater_id=?,updater=?
						 where issuer=? and subject=? and id=? and version=? and not deleted
						""",
				body.name().strip(), body.description(), JSON.writeValueAsString(body.nodes()), actor.subject(),
				actor.recordName(), actor.issuer(), actor.subject(), parseUuid(id), body.version()));
		this.audit.record(actor, "PIPELINE_FLOW", id, "UPDATE");
	}

	/** 在同一个事务中切换部署指针和复制不可变规则。 */
	public void publish(AuthenticatedIdentity actor, String id, long version, List<FlowInputDTO> inputs) {
		UUID key = parseUuid(id);
		changed(requireDslContext().execute("""
				 update ont_pipeline_flow set published_version=published_version+1,version=version+1,update_time=now(),
				   updater_id=?,updater=?
				 where issuer=? and subject=? and id=? and version=? and not deleted
				""", actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), key, version));
		changed(requireDslContext().execute(
				"""
						 insert into ont_pipeline_release(flow_id,release_no,name,description,nodes,inputs,creator_id,creator)
						 select id,published_version,name,description,nodes,cast(? as jsonb),?,? from ont_pipeline_flow where id=?
						""",
				JSON.writeValueAsString(inputs), actor.subject(), actor.recordName(), key));
		this.audit.record(actor, "PIPELINE_FLOW", id, "PUBLISH");
	}

	/** 删除后不再允许打开或部署管道，仍可由数据集读取历史规则。 */
	public void remove(AuthenticatedIdentity actor, String id, long version) {
		changed(requireDslContext().execute("""
				    update ont_pipeline_flow set deleted=true,version=version+1,update_time=now(),updater_id=?,updater=?
				    where issuer=? and subject=? and id=? and version=? and not deleted
				""", actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), parseUuid(id), version));
		this.audit.record(actor, "PIPELINE_FLOW", id, "DELETE");
	}

	private static void changed(int count) {
		if (count != 1)
			throw new BusinessException(409, "FLOW_CHANGED", "管道已变更，请刷新后重试");
	}

	/** 只记录受控原因和读取范围，不保存样例。 */
	public void insertRun(AuthenticatedIdentity actor, String runId, String id, long release, Instant started, int rows,
			String outcome, List<FlowFaultDTO> faults) {
		UUID run = parseUuid(runId);
		requireDslContext().execute("""
				 insert into ont_pipeline_run(id,flow_id,release_no,started_at,row_count,outcome,creator_id,creator)
				 values(?,?,?,cast(? as timestamptz),?,?,?,?)
				""", run, parseUuid(id), release, started.toString(), rows, outcome, actor.subject(),
				actor.recordName());
		for (FlowFaultDTO fault : faults) {
			requireDslContext().execute("insert into ont_pipeline_issue(id,run_id,node_id,reason) values(?,?,?,?)",
					UUID.randomUUID(), run, fault.nodeId(), fault.reason());
		}
	}

	private FlowIssueDTO issue(Record row) {
		if (row == null)
			throw new BusinessException(404, "ISSUE_MISSING", "质量问题不存在");
		return new FlowIssueDTO(row.get("id", String.class), row.get("release_no", Long.class),
				row.get("node_id", String.class), row.get("reason", String.class), row.get("run_id", String.class),
				instant(row, "started_at"), creationAudit(row));
	}

	/** 分页加载本人的质量问题，保留原运行关联。 */
	public AccessPage<FlowIssueDTO> issues(AuthenticatedIdentity actor, String id, int page, int size) {
		UUID key = parseUuid(id);
		long total = requireDslContext().fetchSingle("select count(*) " + ISSUES, actor.issuer(), actor.subject(), key)
			.get(0, Long.class);
		return new AccessPage<>(requireDslContext()
			.fetch(COLUMNS + ISSUES + " order by r.started_at desc,i.id limit ? offset ?", actor.issuer(),
					actor.subject(), key, size, (page - 1) * size)
			.map(this::issue), total);
	}

}
