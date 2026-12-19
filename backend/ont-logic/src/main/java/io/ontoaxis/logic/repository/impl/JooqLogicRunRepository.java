package io.ontoaxis.logic.repository.impl;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicRunDTO;
import org.jooq.DSLContext;
import org.jooq.Record;

import org.springframework.stereotype.Repository;

/**
 * 运行记录仅追加摘要。负责人过滤先于计数及分页。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqLogicRunRepository extends AbstractJooqRepository {

	private static final String SCOPE = """
			from ont_logic_run r join ont_logic_function f on f.id=r.function_id
			where f.id=? and f.issuer=? and f.subject=? and f.deleted_at is null
			""";

	/**
	 * @param context 参加应用事务的数据库上下文
	 */
	public JooqLogicRunRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "LOGIC_UNAVAILABLE", "函数运行记录暂不可用"));
	}

	/**
	 * @param actor 发起人
	 * @param policyVersion 执行时的授权指纹
	 * @param run 不含原始参数的执行概况
	 * @return 带数据库登记时间的已提交摘要
	 */
	public LogicRunDTO append(AuthenticatedIdentity actor, String policyVersion, LogicRunDTO run) {
		Record row = requireDslContext().fetchSingle(
				"""
						insert into ont_logic_run(id,function_id,version,release_no,mode,caller,policy_version,
						    status,message,elapsed_us,creator_id,creator)
						values(?,?,?,?,?,?,?,?,?,?,?,?)
						returning id,function_id,version,release_no,mode,caller,status,message,elapsed_us,creator_id,creator,create_time
						""",
				parseUuid(run.id()), parseUuid(run.functionId()), run.version(), run.release(), run.mode(),
				run.caller(), policyVersion, run.status(), run.message(), run.elapsedUs(), actor.subject(),
				actor.recordName());
		return mapLogicRun(row);
	}

	/**
	 * @param actor 负责人
	 * @param id 函数标识
	 * @param page 页码
	 * @param size 每页数量
	 * @return 按登记时间倒序分页
	 */
	public AccessPage<LogicRunDTO> list(AuthenticatedIdentity actor, String id, int page, int size) {
		DSLContext db = requireDslContext();
		UUID key = parseUuid(id);
		long total = db.fetchSingle("select count(*) " + SCOPE, key, actor.issuer(), actor.subject())
			.get(0, Long.class);
		List<LogicRunDTO> items = db
			.fetch("""
					select r.id,r.function_id,r.version,r.release_no,r.mode,r.caller,r.status,r.message,r.elapsed_us,
					       r.creator_id,r.creator,r.create_time
					""" + SCOPE + " order by r.create_time desc,r.id limit ? offset ?", key, actor.issuer(),
					actor.subject(), size, (page - 1L) * size)
			.map(this::mapLogicRun);
		return new AccessPage<>(items, total);
	}

	/**
	 * @param actor 当前访问者
	 * @param runId 运行记录标识
	 * @return 仍可见的运行摘要
	 */
	public LogicRunDTO detail(AuthenticatedIdentity actor, String runId) {
		return requireDslContext().fetchOptional("""
				select r.id,r.function_id,r.version,r.release_no,r.mode,r.caller,r.status,r.message,r.elapsed_us,
				       r.creator_id,r.creator,r.create_time
				from ont_logic_run r join ont_logic_function f on f.id=r.function_id
				where r.id=? and f.issuer=? and f.subject=? and f.deleted_at is null
				""", parseUuid(runId), actor.issuer(), actor.subject())
			.map(this::mapLogicRun)
			.orElseThrow(() -> new BusinessException(404, "LOGIC_RUN_NOT_FOUND", "函数运行记录不可用"));
	}

	/**
	 * @param row 记录摘要列
	 * @return 运行概况
	 */
	private LogicRunDTO mapLogicRun(Record row) {
		return new LogicRunDTO(row.get("id", String.class), row.get("function_id", String.class),
				row.get("version", Long.class), row.get("release_no", Long.class), row.get("mode", String.class),
				row.get("caller", String.class), row.get("status", String.class), row.get("message", String.class),
				row.get("elapsed_us", Long.class), creationAudit(row));
	}

}
