package io.ontoaxis.aip.service.impl;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;

import io.ontoaxis.aip.dto.ChatActionDTO;
import io.ontoaxis.aip.dto.ChatPreviewDTO;
import io.ontoaxis.aip.dto.ChatSummaryDTO;
import io.ontoaxis.aip.repository.impl.JooqChatConfirmationRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionResultDTO;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 签发和核验会话动作凭证。先提交用户确认事实，随后由动作模块独立执行、审批或记录失败。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ChatConfirmationService {

	private static final SecureRandom RANDOM = new SecureRandom();

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
		.build();

	private final JooqChatConfirmationRepository jooqChatConfirmationRepository;

	/**
	 * @param jooqChatConfirmationRepository 本人预检和确认凭据
	 */
	public ChatConfirmationService(JooqChatConfirmationRepository jooqChatConfirmationRepository) {
		this.jooqChatConfirmationRepository = jooqChatConfirmationRepository;
	}

	/**
	 * @param actor 当前发起人
	 * @param chat 预检时的本人会话
	 * @param actionId 指定动作
	 * @param proposal 原始命令
	 * @param result 已校验的变更预览
	 * @return 供用户核对的影响及本次确认凭证
	 */
	@Transactional
	public ChatPreviewDTO issue(AuthenticatedIdentity actor, ChatSummaryDTO chat, String actionId,
			ChatActionDTO proposal, ActionResultDTO result) {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		String token = HexFormat.of().formatHex(bytes);
		var expiresAt = this.jooqChatConfirmationRepository.issue(actor, chat, actionId, proposal,
				digest(token, actionId, proposal));
		return new ChatPreviewDTO(token, expiresAt, result);
	}

	/**
	 * @param actor 当前发起人
	 * @param id 会话标识
	 * @param actionId 指定动作
	 * @param proposal 待复核的命令
	 * @param token 本次确认凭证
	 */
	@Transactional
	public void accept(AuthenticatedIdentity actor, String id, String actionId, ChatActionDTO proposal, String token) {
		this.jooqChatConfirmationRepository.accept(actor, id, actionId, proposal.request().requestId(),
				digest(token, actionId, proposal));
	}

	/**
	 * 对完整请求按键名排序序列化，允许客户端重排参数，保留所有版本、标识和值的差异。
	 * @param token 随机凭证
	 * @param actionId 标准化的动作标识
	 * @param proposal 本次命令及依据
	 * @return 不含可回显凭证的摘要
	 */
	private String digest(String token, String actionId, ChatActionDTO proposal) {
		try {
			var bytes = JSON.writeValueAsBytes(List.of(token, actionId, proposal));
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("缺少 SHA-256 支持", exception);
		}
	}

}
