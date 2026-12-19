package io.ontoaxis.workshop.repository.impl;

import java.util.List;
import java.util.UUID;
import java.util.Set;
import java.util.Optional;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.workshop.dto.LineageBranchDTO;
import io.ontoaxis.workshop.dto.LineageBranchChangeDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 分支所有权及版本控制，清单只持久化资源标识和版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqLineageBranchRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 数据库连接
	 * @param resourceAuditService 普通资源变更审计
	 */
	public JooqLineageBranchRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "BRANCH_STORAGE", "分支存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 当前主体
	 * @param keys 当前可见的资源和函数
	 * @param page 页码
	 * @return 全部变更项仍可见的分支
	 */
	public List<LineageBranchDTO> list(AuthenticatedIdentity actor, Set<String> keys, int page) {
		return requireDslContext().fetch("""
				with visible as (select jsonb_array_elements_text(?::jsonb) as key)
				select b.* from ont_workshop_lineage_branch b where issuer=? and creator_id=?
				and not exists(select 1 from jsonb_array_elements(b.changes) e
					where (e->>'kind')||':'||(e->>'resourceId') not in (select key from visible)
					or 'FUNCTION:'||(e->>'functionId') not in (select key from visible))
				order by update_time desc,id limit 20 offset ?
				""", JSON.writeValueAsString(keys), actor.issuer(), actor.subject(), (page - 1L) * 20)
			.map(this::branch);
	}

	/**
	 * @param actor 当前主体
	 * @param id 分支标识
	 * @param version 预期分支版本
	 * @return 已锁定的分支，串行化提交、撤回和合并
	 */
	public LineageBranchDTO lock(AuthenticatedIdentity actor, UUID id, long version) {
		var row = requireDslContext().fetchOne("""
				select * from ont_workshop_lineage_branch where id=? and issuer=? and creator_id=? for update
				""", id, actor.issuer(), actor.subject());
		if (row == null)
			throw new BusinessException(404, "BRANCH_NOT_FOUND", "找不到工作流分支");
		if (row.get("version", long.class) != version)
			throw conflict();
		return branch(row);
	}

	/**
	 * @param actor 操作人
	 * @param id 分支标识
	 * @param version 预期版本，新建时为零
	 * @param name 分支名称
	 * @param status 目标状态
	 * @param changes 已验证的变更
	 * @param operation 固定审计操作
	 * @return 新版本及审计信息
	 */
	public LineageBranchDTO save(AuthenticatedIdentity actor, UUID id, long version, String name, String status,
			List<LineageBranchChangeDTO> changes, String operation) {
		var db = requireDslContext();
		String json = JSON.writeValueAsString(changes);
		var row = version == 0
				? db.fetchOne(
						"""
								insert into ont_workshop_lineage_branch(id,issuer,name,version,status,changes,creator_id,creator,updater_id,updater)
								values(?,?,?,1,?,?::jsonb,?,?,?,?) returning *
								""",
						id, actor.issuer(), name, status, json, actor.subject(), actor.recordName(), actor.subject(),
						actor.recordName())
				: db.fetchOne(
						"""
								update ont_workshop_lineage_branch set name=?,version=version+1,status=?,changes=?::jsonb,
								updater_id=?,updater=?,update_time=now() where id=? and issuer=? and creator_id=? and version=? returning *
								""",
						name, status, json, actor.subject(), actor.recordName(), id, actor.issuer(), actor.subject(),
						version);
		if (row == null)
			throw conflict();
		resourceAuditService.record(actor, "LINEAGE_BRANCH", id.toString(), operation);
		return branch(row);
	}

	private BusinessException conflict() {
		return new BusinessException(409, "BRANCH_CONFLICT", "分支已更新，请刷新重试");
	}

	private LineageBranchDTO branch(Record row) {
		return new LineageBranchDTO(row.get("id", String.class), row.get("name", String.class),
				row.get("version", long.class), row.get("status", String.class),
				List.of(JSON.readValue(row.get("changes", String.class), LineageBranchChangeDTO[].class)),
				recordAudit(row));
	}

}
