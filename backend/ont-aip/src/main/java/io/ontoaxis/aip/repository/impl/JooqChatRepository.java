package io.ontoaxis.aip.repository.impl;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.aip.dto.ChatAskDTO;
import io.ontoaxis.aip.dto.ChatReferenceDTO;
import io.ontoaxis.aip.dto.ChatSummaryDTO;
import io.ontoaxis.aip.dto.ChatTurnDTO;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 会话按签发方、主体双重隔离。问答按会话版本顺序提交，调用模型期间仅保留有期限的令牌。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqChatRepository extends AbstractJooqRepository {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqChatRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	private static final String HEAD = """
			select id,title,version,creator_id,creator,create_time,updater_id,updater,update_time
			from ont_aip_chat where issuer=? and subject=?
			""";

	private static final String SEARCH = " and position(lower(?) in lower(title))>0";

	private static final String FREE = " and (reserved_until is null or reserved_until<=now())";

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 业务库
	 * @param resourceAuditService 提交后操作审计
	 */
	public JooqChatRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "CHAT_UNAVAILABLE", "会话存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 当前主体
	 * @param q 标题关键词
	 * @param page 页码
	 * @param size 每页数量
	 * @return 本人可见会话和总数
	 */
	public AccessPage<ChatSummaryDTO> list(AuthenticatedIdentity actor, String q, int page, int size) {
		var db = requireDslContext();
		long total = db
			.fetchSingle("select count(*) from ont_aip_chat where issuer=? and subject=?" + SEARCH, actor.issuer(),
					actor.subject(), q)
			.get(0, Long.class);
		var rows = db.fetch(HEAD + SEARCH + " order by update_time desc,id limit ? offset ?", actor.issuer(),
				actor.subject(), q, size, (page - 1L) * size);
		return new AccessPage<>(rows.map(this::summary), total);
	}

	/**
	 * @param actor 当前主体
	 * @param title 新标题
	 * @return 新会话
	 */
	public ChatSummaryDTO create(AuthenticatedIdentity actor, String title) {
		UUID id = UUID.randomUUID();
		int affected = requireDslContext().execute("""
				insert into ont_aip_chat(id,issuer,subject,title,creator_id,creator,updater_id,updater)
				values(?,?,?,?,?,?,?,?)
				""", id, actor.issuer(), actor.subject(), title, actor.subject(), actor.recordName(), actor.subject(),
				actor.recordName());
		changed(affected);
		this.resourceAuditService.record(actor, "AIP_CHAT", id.toString(), "CREATE");
		return loadChatSummary(actor, id.toString());
	}

	/**
	 * @param actor 当前主体
	 * @param id 会话标识
	 * @return 当前版本
	 */
	public ChatSummaryDTO loadChatSummary(AuthenticatedIdentity actor, String id) {
		Record row = requireDslContext().fetchOne(HEAD + " and id=?", actor.issuer(), actor.subject(), parseUuid(id));
		if (row == null)
			throw new BusinessException(404, "CHAT_MISSING", "会话不存在或不可访问");
		return summary(row);
	}

	/**
	 * @param actor 当前主体
	 * @param chat 会话头版本
	 * @return 与会话版本对应的已提交轮次
	 */
	public List<ChatTurnDTO> turns(AuthenticatedIdentity actor, ChatSummaryDTO chat) {
		return requireDslContext()
			.fetch("""
					select m.id,m.question,m.answer,m.model,m.evidence::text as evidence,m.creator_id,m.creator,m.create_time
					from ont_aip_message m join ont_aip_chat c on c.id=m.chat_id
					where c.issuer=? and c.subject=? and c.id=? and m.turn_no<? order by m.turn_no
					""",
					actor.issuer(), actor.subject(), parseUuid(chat.id()), chat.version())
			.map(row -> new ChatTurnDTO(row.get("id", String.class), row.get("question", String.class),
					row.get("answer", String.class), row.get("model", String.class),
					Arrays.asList(JSON.readValue(row.get("evidence", String.class), ChatReferenceDTO[].class)),
					creationAudit(row)));
	}

	/**
	 * @param actor 本人身份
	 * @param messageId 不可变消息标识
	 * @return 已提交轮次，仅返回固定范围的摘录和需复核的引用
	 */
	public ChatTurnDTO message(AuthenticatedIdentity actor, String messageId) {
		var row = requireDslContext().fetchOne("""
				select m.id,m.question,left(m.answer,3200) as answer,m.model,m.evidence::text as evidence,
				    m.creator_id,m.creator,m.create_time
				from ont_aip_message m join ont_aip_chat c on c.id=m.chat_id
				where c.issuer=? and c.subject=? and m.id=? and m.turn_no<c.version
				""", actor.issuer(), actor.subject(), parseUuid(messageId));
		if (row == null)
			throw new BusinessException(404, "CHAT_MESSAGE_MISSING", "消息不存在或不可访问");
		return new ChatTurnDTO(row.get("id", String.class), row.get("question", String.class),
				row.get("answer", String.class), row.get("model", String.class),
				Arrays.asList(JSON.readValue(row.get("evidence", String.class), ChatReferenceDTO[].class)),
				creationAudit(row));
	}

	/**
	 * @param actor 当前主体
	 * @param id 会话标识
	 * @param version 当前会话版本
	 * @param token 一次问答令牌
	 */
	public void reserve(AuthenticatedIdentity actor, String id, long version, UUID token) {
		changed(requireDslContext().execute("""
				update ont_aip_chat set reservation=?,reserved_until=now()+interval '1 minute'
				where issuer=? and subject=? and id=? and version=? and version<=50
				""" + FREE, token, actor.issuer(), actor.subject(), parseUuid(id), version));
	}

	/**
	 * @param actor 当前主体
	 * @param id 会话标识
	 * @param token 本次问答令牌，避免释放他人后续请求
	 */
	public void cancel(AuthenticatedIdentity actor, String id, UUID token) {
		requireDslContext().execute("""
				update ont_aip_chat set reservation=null,reserved_until=null
				where issuer=? and subject=? and id=? and reservation=?
				""", actor.issuer(), actor.subject(), parseUuid(id), token);
	}

	/**
	 * @param actor 当前主体
	 * @param id 会话标识
	 * @param token 当前提交令牌
	 * @param input 问题和固定模型
	 * @param answer 模型回复，无模型时为空
	 * @param references 已授权的实际依据
	 */
	public void append(AuthenticatedIdentity actor, String id, UUID token, ChatAskDTO input, String answer,
			List<ChatReferenceDTO> references) {
		var db = requireDslContext();
		changed(db.execute("""
				update ont_aip_chat set version=version+1,updater_id=?,updater=?,update_time=now(),
				    reservation=null,reserved_until=null
				where issuer=? and subject=? and id=? and version=? and reservation=? and reserved_until>now()
				""", actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), parseUuid(id),
				input.version(), token));
		changed(db.execute("""
				insert into ont_aip_message(id,chat_id,turn_no,question,answer,evidence,provider_id,provider_version,
				    model,prompt_version,creator_id,creator)
				values(?,?,?,?,?,?::jsonb,?,?,?,?,?,?)
				""", UUID.randomUUID(), parseUuid(id), input.version(), input.question(), answer,
				JSON.writeValueAsString(references), input.providerId(), input.providerVersion(), input.model(),
				input.model().isEmpty() ? 0 : 1, actor.subject(), actor.recordName()));
		this.resourceAuditService.record(actor, "AIP_CHAT", id, "ASK");
	}

	/**
	 * @param actor 当前主体
	 * @param id 会话标识
	 * @param version 预期版本
	 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		changed(requireDslContext().execute(
				"delete from ont_aip_chat where issuer=? and subject=? and id=? and version=?" + FREE, actor.issuer(),
				actor.subject(), parseUuid(id), version));
		this.resourceAuditService.record(actor, "AIP_CHAT", id, "DELETE");
	}

	/**
	 * @param row 会话头行
	 * @return 摘要与审计记录
	 */
	private ChatSummaryDTO summary(Record row) {
		return new ChatSummaryDTO(row.get("id", String.class), row.get("title", String.class),
				row.get("version", Long.class), recordAudit(row));
	}

	/**
	 * @param affected 预期命中一条记录
	 */
	private void changed(int affected) {
		if (affected != 1) {
			LOG.debug("会话写入冲突 affected={}", affected);
			throw new BusinessException(409, "CHAT_CONFLICT", "会话已更新或正在处理，请稍后刷新");
		}
	}

}
