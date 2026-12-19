package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.UUID;

import io.ontoaxis.aip.dto.ChatAskDTO;
import io.ontoaxis.aip.dto.ChatReferenceDTO;
import io.ontoaxis.aip.repository.impl.JooqChatRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在模型调用前后分别预留和提交轮次，调用网络时不占用数据库连接或事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ChatStorageService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ChatStorageService.class);

	private final JooqChatRepository jooqChatRepository;

	/**
	 * @param jooqChatRepository 会话持久化
	 */
	public ChatStorageService(JooqChatRepository jooqChatRepository) {
		this.jooqChatRepository = jooqChatRepository;
	}

	/**
	 * @param actor 当前主体
	 * @param id 会话标识
	 * @param version 预期工作版本
	 * @return 本轮唯一执行凭据
	 */
	@Transactional
	public UUID reserve(AuthenticatedIdentity actor, String id, long version) {
		var chat = this.jooqChatRepository.loadChatSummary(actor, id);
		if (chat.version() > 50)
			throw new BusinessException(422, "CHAT_LIMIT", "当前会话已有 50 轮问答，请新建会话");
		UUID token = UUID.randomUUID();
		this.jooqChatRepository.reserve(actor, id, version, token);
		return token;
	}

	/**
	 * @param actor 当前主体
	 * @param id 会话标识
	 * @param token 本轮令牌
	 * @param input 本轮输入
	 * @param answer 模型返回值
	 * @param references 生效版本
	 */
	@Transactional
	public void finish(AuthenticatedIdentity actor, String id, UUID token, ChatAskDTO input, String answer,
			List<ChatReferenceDTO> references) {
		this.jooqChatRepository.append(actor, id, token, input, answer, references);
		LOG.info("完成问答 turn={} generated={} references={}", input.version(), !input.model().isEmpty(),
				references.size());
	}

	/**
	 * @param actor 当前主体
	 * @param id 会话标识
	 * @param token 仅释放当前轮次的预留
	 */
	@Transactional
	public void cancel(AuthenticatedIdentity actor, String id, UUID token) {
		this.jooqChatRepository.cancel(actor, id, token);
	}

}
