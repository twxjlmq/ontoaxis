package io.ontoaxis.aip.service.impl;

import java.util.HashSet;

import io.ontoaxis.aip.dto.ChatActionDTO;
import io.ontoaxis.aip.dto.ChatPreviewDTO;
import io.ontoaxis.aip.dto.ChatSummaryDTO;
import io.ontoaxis.aip.repository.impl.JooqChatRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.wiki.service.WikiService;

import org.springframework.stereotype.Service;

/**
 * 管理会话动作的两步提交。模型回复不能直接进入动作执行流程。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ChatActionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ChatActionService.class);

	private final JooqChatRepository jooqChatRepository;

	private final WikiService wikiService;

	private final ActionExecutionService actionExecutionService;

	private final ChatConfirmationService chatConfirmationService;

	private final AgentRunStorageService agentRunStorageService;

	/**
	 * @param jooqChatRepository 会话归属检查
	 * @param wikiService 依据的有效性及权限复核
	 * @param actionExecutionService 正式动作校验和提交
	 * @param chatConfirmationService 短期确认凭证
	 * @param agentRunStorageService 助手转入会话的来源约束
	 */
	public ChatActionService(JooqChatRepository jooqChatRepository, WikiService wikiService,
			ActionExecutionService actionExecutionService, ChatConfirmationService chatConfirmationService,
			AgentRunStorageService agentRunStorageService) {
		this.jooqChatRepository = jooqChatRepository;
		this.wikiService = wikiService;
		this.actionExecutionService = actionExecutionService;
		this.chatConfirmationService = chatConfirmationService;
		this.agentRunStorageService = agentRunStorageService;
	}

	/**
	 * @param actor 当前发起人
	 * @param id 本人会话
	 * @param actionId 动作标识
	 * @param proposal 用户填写的命令及依据
	 * @return 无写入副作用的变更预览和短期凭证
	 */
	public ChatPreviewDTO preview(AuthenticatedIdentity actor, String id, String actionId, ChatActionDTO proposal) {
		String action = UuidIdentifier.normalize(actionId);
		var chat = validate(actor, id, action, proposal);
		LOG.debug("预检会话动作 actionId={} requestId={} references={}", action, proposal.request().requestId(),
				proposal.references().size());
		var result = this.actionExecutionService.preview(actor, action, proposal.request());
		return this.chatConfirmationService.issue(actor, chat, action, proposal, result);
	}

	/**
	 * @param actor 当前发起人
	 * @param id 本人会话
	 * @param actionId 动作标识
	 * @param proposal 待确认命令及原依据
	 * @param token 预检凭证
	 * @param confirmed 用户已确认变更
	 * @return 动作执行记录或待审核记录
	 */
	public ActionRunDTO confirm(AuthenticatedIdentity actor, String id, String actionId, ChatActionDTO proposal,
			String token, boolean confirmed) {
		if (!confirmed)
			throw new BusinessException(422, "CHAT_CONFIRMATION_REQUIRED", "请核对动作影响后再确认提交");
		String action = UuidIdentifier.normalize(actionId);
		validate(actor, id, action, proposal);
		this.chatConfirmationService.accept(actor, id, action, proposal, token);
		var run = this.actionExecutionService.execute(actor, action, proposal.request());
		LOG.info("会话动作已提交 actionId={} requestId={} status={}", action, run.id(), run.status());
		return run;
	}

	/**
	 * 预检和确认都检查会话归属及知识发布版本。已失效、被撤权或重复的依据拒绝提交。
	 * @param actor 当前发起人
	 * @param id 本人会话
	 * @param action 已规范化的动作标识
	 * @param proposal 动作建议
	 * @return 当前有效会话
	 */
	private ChatSummaryDTO validate(AuthenticatedIdentity actor, String id, String action, ChatActionDTO proposal) {
		var chat = this.jooqChatRepository.loadChatSummary(actor, id);
		UuidIdentifier.parse(proposal.request().requestId());
		var references = proposal.references();
		if (references.size() > 3 || new HashSet<>(references).size() != references.size())
			throw new BusinessException(422, "CHAT_EVIDENCE_INVALID", "请选择最多三条不同的知识依据");
		if (this.agentRunStorageService.validateHandoff(actor, id, action, proposal))
			return chat;
		for (var reference : references)
			this.wikiService.citation(actor, reference.id(), reference.release());
		return chat;
	}

}
