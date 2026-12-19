package io.ontoaxis.aip.service.impl;

import io.ontoaxis.aip.repository.impl.JooqChatRepository;
import io.ontoaxis.aip.security.ChatAccess;
import io.ontoaxis.aip.service.ChatSourceReader;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.wiki.dto.WikiEvidenceDTO;
import io.ontoaxis.wiki.dto.WikiSourceDTO;

import org.springframework.stereotype.Service;

/**
 * 本人会话的固定摘录，消息不可修改且版本为一。调用方必须复核全部知识依据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultChatSourceReader implements ChatSourceReader {

	private final JooqChatRepository jooqChatRepository;

	private final ChatAccess chatAccess;

	/**
	 * @param jooqChatRepository 本人已提交消息
	 * @param chatAccess 会话回放授权
	 */
	public DefaultChatSourceReader(JooqChatRepository jooqChatRepository, ChatAccess chatAccess) {
		this.jooqChatRepository = jooqChatRepository;
		this.chatAccess = chatAccess;
	}

	@Override
	public WikiSourceDTO read(AuthenticatedIdentity actor, String messageId) {
		var message = this.jooqChatRepository.message(actor, messageId);
		boolean model = !message.model().isEmpty();
		if (!this.chatAccess.canReplay(actor, model, true))
			throw new BusinessException(403, "CHAT_MESSAGE_DENIED", "当前无权访问该消息");
		var evidence = message.references()
			.stream()
			.map(item -> new WikiEvidenceDTO(item.id(), item.release()))
			.toList();
		var excerpt = new StringBuilder("用户提问：").append(message.question());
		if (model)
			excerpt.append("\n模型答复摘录（未经核实）：").append(message.answer());
		for (var ref : evidence)
			excerpt.append("\n知识依据：").append(ref.id()).append(" · v").append(ref.release());
		return new WikiSourceDTO(excerpt.toString(), 1, evidence);
	}

}
