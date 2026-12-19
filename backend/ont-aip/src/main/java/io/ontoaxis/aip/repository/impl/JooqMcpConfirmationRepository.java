package io.ontoaxis.aip.repository.impl;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import io.ontoaxis.aip.dto.McpConfirmationDTO;
import io.ontoaxis.aip.dto.McpConfirmationStatusDTO;
import io.ontoaxis.mcp.service.McpPersonalAccess;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionDefinitionDTO;
import io.ontoaxis.object.dto.ActionRequestDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 以令牌和调用方请求号去重。服务端另行分配确认号作为动作幂等键，客户端无法指定执行记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqMcpConfirmationRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String PENDING = """
			from ont_aip_mcp_confirmation where issuer=? and subject=?
			and status='WAITING_CONFIRMATION' and expires_at>statement_timestamp()
			""";

	private final ResourceAuditService audit;

	/** 注入业务数据库和提交后审计服务。 */
	public JooqMcpConfirmationRepository(Optional<DSLContext> context, ResourceAuditService audit) {
		super(context, () -> new BusinessException(503, "MCP_STORE_UNAVAILABLE", "动作确认服务不可用"));
		this.audit = audit;
	}

	/** 只读重放。相同标识的不同内容始终冲突，过期不能重置。 */
	public Optional<McpConfirmationStatusDTO> replay(AuthenticatedIdentity actor, McpPersonalAccess.Token token,
			String actionId, ActionRequestDTO request) {
		var row = requireDslContext().fetchOne("""
				select id, case when status='WAITING_CONFIRMATION' and expires_at<=clock_timestamp()
				    then 'EXPIRED' else status end as state,
				    credential_version=? and action_id=? and digest=sha256(convert_to(?::jsonb::text,'UTF8')) as matches
				from ont_aip_mcp_confirmation where credential_id=? and request_id=? and issuer=? and subject=?
				""", token.version(), parseUuid(actionId), JSON.writeValueAsString(request), parseUuid(token.id()),
				parseUuid(request.requestId()), actor.issuer(), actor.subject());
		if (row == null)
			return Optional.empty();
		if (!row.get("matches", Boolean.class))
			throw conflict();
		return Optional.of(new McpConfirmationStatusDTO(row.get("id", String.class), row.get("state", String.class)));
	}

	/** 分批清除过期参数，再尝试登记一次性请求；并发重复插入由上层按相同参数重读。 */
	public Optional<McpConfirmationStatusDTO> issue(AuthenticatedIdentity actor, McpPersonalAccess.Token token,
			String actionId, ActionRequestDTO request, ActionDefinitionDTO definition) {
		var db = requireDslContext();
		db.execute("""
				update ont_aip_mcp_confirmation set status='EXPIRED',command=null,update_time=now(),
				    updater_id='SYSTEM',updater=null where id in (select id from ont_aip_mcp_confirmation
				    where status='WAITING_CONFIRMATION' and expires_at<=now() order by expires_at limit 100
				    for update skip locked)
				""");
		var id = UUID.randomUUID();
		String body = JSON.writeValueAsString(request);
		int inserted = db.execute("""
				insert into ont_aip_mcp_confirmation(id,issuer,subject,credential_id,credential_version,request_id,
				    action_id,action_version,name,effect,approval_required,command,digest,status,expires_at,
				    creator_id,creator,updater_id,updater)
				values(?,?,?,?,?,?,?,?,?,?,?,?::jsonb,sha256(convert_to(?::jsonb::text,'UTF8')),
				    'WAITING_CONFIRMATION',clock_timestamp()+interval '10 minutes',?,?,?,?)
				on conflict(credential_id,request_id) do nothing
				""", id, actor.issuer(), actor.subject(), parseUuid(token.id()), token.version(),
				parseUuid(request.requestId()), parseUuid(actionId), request.version(), definition.name(),
				definition.effect(), !definition.reviewer().isBlank(), body, body, actor.subject(), actor.recordName(),
				actor.subject(), actor.recordName());
		if (inserted == 0)
			return Optional.empty();
		audit.record(actor, "MCP_CONFIRMATION", id.toString(), "CREATE");
		return Optional.of(new McpConfirmationStatusDTO(id.toString(), "WAITING_CONFIRMATION"));
	}

	/** 只列本人等待处理的请求，不加载动作参数。 */
	public AccessPage<McpConfirmationDTO> list(AuthenticatedIdentity actor, int page, int size) {
		var db = requireDslContext();
		long total = db.fetchSingle("select count(*) " + PENDING, actor.issuer(), actor.subject()).get(0, Long.class);
		var rows = db.fetch("""
				select id,action_id,name,action_version,effect,approval_required,credential_id,create_time,expires_at
				""" + PENDING + " order by create_time desc,id limit ? offset ?", actor.issuer(), actor.subject(), size,
				(page - 1) * size);
		return new AccessPage<>(rows.map(this::mapConfirmation), total);
	}

	/** 原始命令仅在当前署名人查看详情或确认时恢复。 */
	public Pending pending(AuthenticatedIdentity actor, String id, boolean lock) {
		var row = requireDslContext().fetchOne("select * " + PENDING + " and id=?" + (lock ? " for update" : ""),
				actor.issuer(), actor.subject(), parseUuid(id));
		if (row == null)
			throw new BusinessException(404, "MCP_CONFIRMATION_MISSING", "确认请求已失效或不存在");
		var data = mapConfirmation(row);
		var original = JSON.readValue(row.get("command", String.class), ActionRequestDTO.class);
		var request = new ActionRequestDTO(data.id(), original.version(), original.objectId(), original.objectVersion(),
				original.targetId(), original.targetVersion(), original.linkId(), original.linkVersion(),
				original.values());
		return new Pending(data,
				new McpPersonalAccess.Token(data.credentialId(), row.get("credential_version", Long.class)), request);
	}

	/** 仅持有请求且在时限内的本人可领取一次；领取和提交动作使用同一事务。 */
	public void decide(AuthenticatedIdentity actor, String id, boolean confirm) {
		int changed = requireDslContext().execute("""
				update ont_aip_mcp_confirmation set status=?,command=null,updater_id=?,updater=?,update_time=now()
				where issuer=? and subject=? and id=? and status='WAITING_CONFIRMATION' and expires_at>clock_timestamp()
				""", confirm ? "SUBMITTED" : "REJECTED", actor.subject(), actor.recordName(), actor.issuer(),
				actor.subject(), parseUuid(id));
		if (changed != 1)
			throw conflict();
		audit.record(actor, "MCP_CONFIRMATION", id, confirm ? "CONFIRM" : "REJECT");
	}

	private McpConfirmationDTO mapConfirmation(Record row) {
		return new McpConfirmationDTO(row.get("id", String.class), row.get("action_id", String.class),
				row.get("name", String.class), row.get("action_version", long.class), row.get("effect", String.class),
				row.get("approval_required", boolean.class), row.get("credential_id", String.class),
				row.get("create_time", OffsetDateTime.class), row.get("expires_at", OffsetDateTime.class));
	}

	private BusinessException conflict() {
		return new BusinessException(409, "MCP_CONFIRMATION_CONFLICT", "确认已处理、已过期或请求内容不一致");
	}

	/** 等待本人复核的原始命令与授权来源。 */
	public record Pending(McpConfirmationDTO confirmation, McpPersonalAccess.Token token, ActionRequestDTO request) {
		@Override
		public String toString() {
			return "Pending[redacted]";
		}
	}

}
