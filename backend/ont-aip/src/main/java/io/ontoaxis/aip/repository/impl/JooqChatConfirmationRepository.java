package io.ontoaxis.aip.repository.impl;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;

import io.ontoaxis.aip.dto.ChatActionDTO;
import io.ontoaxis.aip.dto.ChatSummaryDTO;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import org.jooq.DSLContext;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 预检只持久化摘要、引用和动作请求标识。执行结论由动作模块按请求标识管理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqChatConfirmationRepository extends AbstractJooqRepository {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqChatConfirmationRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 业务数据库
	 * @param resourceAuditService 提交后审计
	 */
	public JooqChatConfirmationRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "CHAT_UNAVAILABLE", "会话存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * 预检时分批清理未确认的过期项，保留已确认的动作关联。相同请求重新预检后旧凭证作废。
	 * @param actor 当前主体
	 * @param chat 已检查归属的会话
	 * @param actionId 动作标识
	 * @param proposal 动作版本、请求标识和依据
	 * @param digest 原始命令和凭证的摘要
	 * @return 数据库时间计算的过期时间
	 */
	public Instant issue(AuthenticatedIdentity actor, ChatSummaryDTO chat, String actionId, ChatActionDTO proposal,
			String digest) {
		var db = requireDslContext();
		int removed = db.execute("""
				delete from ont_aip_confirmation where request_id in (
				    select request_id from ont_aip_confirmation where confirmed_at is null and expires_at<=now()
				    order by expires_at limit 100 for update skip locked)
				""");
		LOG.trace("清理过期动作预检 count={}", removed);
		var request = proposal.request();
		var row = db.fetchOne("""
				insert into ont_aip_confirmation(request_id,chat_id,chat_version,action_id,action_version,evidence,
				    digest,expires_at,creator_id,creator,updater_id,updater)
				select ?,id,version,?,?,?::jsonb,?,clock_timestamp()+interval '5 minutes',?,?,?,?
				from ont_aip_chat where issuer=? and subject=? and id=? and version=?
				on conflict(request_id) do update set chat_version=excluded.chat_version,
				    action_id=excluded.action_id,action_version=excluded.action_version,evidence=excluded.evidence,
				    digest=excluded.digest,expires_at=excluded.expires_at,updater_id=excluded.updater_id,
				    updater=excluded.updater,update_time=now()
				where ont_aip_confirmation.chat_id=excluded.chat_id and ont_aip_confirmation.confirmed_at is null
				returning expires_at
				""", parseUuid(request.requestId()), parseUuid(actionId), request.version(),
				JSON.writeValueAsString(proposal.references()), digest, actor.subject(), actor.recordName(),
				actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), parseUuid(chat.id()),
				chat.version());
		if (row == null)
			throw conflict();
		this.resourceAuditService.record(actor, "AIP_CONFIRMATION", request.requestId(), "PREVIEW");
		return row.get("expires_at", OffsetDateTime.class).toInstant();
	}

	/**
	 * 按当前主体锁定会话再验证请求，确保与删除、追加问答互斥。重复确认沿用同一动作幂等键。
	 * @param actor 当前主体
	 * @param id 会话标识
	 * @param actionId 动作标识
	 * @param requestId 原动作请求标识
	 * @param digest 提交命令及确认凭证的摘要
	 */
	public void accept(AuthenticatedIdentity actor, String id, String actionId, String requestId, String digest) {
		var db = requireDslContext();
		var row = db.fetchOne("""
				select p.confirmed_at from ont_aip_chat c join ont_aip_confirmation p
				    on p.chat_id=c.id and p.chat_version=c.version
				where c.issuer=? and c.subject=? and c.id=? and p.request_id=? and p.action_id=?
				    and p.digest=? and p.expires_at>clock_timestamp()
				for update of c,p
				""", actor.issuer(), actor.subject(), parseUuid(id), parseUuid(requestId), parseUuid(actionId), digest);
		if (row == null)
			throw conflict();
		if (row.get("confirmed_at") != null)
			return;
		if (db.execute("""
				update ont_aip_confirmation set confirmed_at=clock_timestamp(),updater_id=?,updater=?,update_time=now()
				where request_id=? and confirmed_at is null and expires_at>clock_timestamp()
				""", actor.subject(), actor.recordName(), parseUuid(requestId)) != 1)
			throw conflict();
		this.resourceAuditService.record(actor, "AIP_CONFIRMATION", requestId, "CONFIRM");
	}

	/**
	 * @return 不区分过期、归属或内容变动，避免泄漏其他会话的预检状态
	 */
	private BusinessException conflict() {
		LOG.warn("动作预检凭证或会话版本无效");
		return new BusinessException(409, "CHAT_CONFIRMATION_CONFLICT", "预检已失效或内容发生变化，请重新预检");
	}

}
