package io.ontoaxis.aip.service.impl;

import java.util.List;

import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentDefinitionDTO;
import io.ontoaxis.aip.dto.AgentHandoffDTO;
import io.ontoaxis.aip.dto.ChatActionDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.aip.dto.AgentMetricsDTO;
import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.dto.AgentRunSummaryDTO;
import io.ontoaxis.aip.dto.AgentSessionDTO;
import io.ontoaxis.aip.dto.AgentSessionTurnDTO;
import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.aip.dto.AgentStepDTO;
import io.ontoaxis.aip.dto.AgentTraceDTO;
import io.ontoaxis.aip.dto.ChatDetailDTO;
import io.ontoaxis.aip.repository.impl.JooqAgentRunRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 助手运行记录与反馈。模型执行位于领取请求和写入最终状态两个短事务之间。 转入会话仅建立人工核对入口，实际动作仍走 {@link ChatActionService}
 * 的预检与确认。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AgentRunStorageService {

	private static final SafeLogger LOG = SafeLogger.getLogger(AgentRunStorageService.class);

	private final JooqAgentRunRepository jooqAgentRunRepository;

	private final AgentService agentService;

	private final AgentAccess agentAccess;

	private final ChatService chatService;

	/**
	 * @param jooqAgentRunRepository 运行摘要
	 * @param agentService 助手版本与使用条件
	 * @param agentAccess 转入会话后按来源复核助手授权
	 * @param chatService 本人的会话
	 */
	public AgentRunStorageService(JooqAgentRunRepository jooqAgentRunRepository, AgentService agentService,
			AgentAccess agentAccess, ChatService chatService) {
		this.jooqAgentRunRepository = jooqAgentRunRepository;
		this.agentService = agentService;
		this.agentAccess = agentAccess;
		this.chatService = chatService;
	}

	/**
	 * @param actor 发起人
	 * @param id 助手标识
	 * @param input 已校验的本轮请求
	 */
	@Transactional
	public void start(AuthenticatedIdentity actor, String id, AgentRunDTO input) {
		if (input.keepHistory()) {
			var definition = published(actor, id, input.release());
			if (!definition.tools().isEmpty() || !definition.variables().isEmpty() || !input.variables().isEmpty()
					|| !input.objectFields().isEmpty())
				throw new BusinessException(422, "AGENT_RETENTION_SCOPE", "仅无工具、无应用变量的正式助手允许留存本轮问答");
		}
		this.jooqAgentRunRepository.start(actor, id, input);
		LOG.debug("领取助手运行请求 release={}", input.release());
	}

	/**
	 * @param actor 发起人
	 * @param id 助手标识
	 * @param input 已受理的请求
	 * @param answer 仅持久化步骤摘要和正式建议的动作引用
	 * @param elapsedMs 运行耗时
	 * @param spans 各阶段诊断摘要
	 */
	@Transactional
	public void finish(AuthenticatedIdentity actor, String id, AgentRunDTO input, AgentAnswerDTO answer, long elapsedMs,
			List<AgentSpanDTO> spans) {
		if (!input.requestId().equals(answer.requestId()))
			throw new BusinessException(409, "AGENT_RESULT_MISMATCH", "助手答复与请求不匹配");
		this.jooqAgentRunRepository.complete(actor, id, input.requestId(), answer, elapsedMs, answer.steps(),
				input.keepHistory() ? input.question() : null, spans);
	}

	/**
	 * @param actor 发起人
	 * @param id 助手标识
	 * @param requestId 原请求标识
	 * @param elapsedMs 失败耗时
	 */
	@Transactional
	public void fail(AuthenticatedIdentity actor, String id, String requestId, long elapsedMs) {
		fail(actor, id, requestId, elapsedMs, List.of(), List.of());
	}

	/**
	 * @param actor 发起人
	 * @param id 本人助手
	 * @param requestId 原始请求
	 * @param elapsedMs 失败耗时
	 * @param steps 中断前已完成的步骤摘要
	 * @param spans 含中断位置的执行轨迹
	 */
	@Transactional
	public void fail(AuthenticatedIdentity actor, String id, String requestId, long elapsedMs, List<AgentStepDTO> steps,
			List<AgentSpanDTO> spans) {
		this.jooqAgentRunRepository.complete(actor, id, requestId, null, elapsedMs, steps, null, spans);
		LOG.debug("助手运行已标记失败 steps={} elapsedMs={}", steps.size(), elapsedMs);
	}

	/**
	 * 仅在点选诊断时加载轨迹，沿用助手运行列表的归属限制。
	 * @param actor 当前用户
	 * @param id 本人助手
	 * @param requestId 该助手的运行标识
	 * @return 仅含安全摘要的执行轨迹
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AgentTraceDTO trace(AuthenticatedIdentity actor, String id, String requestId) {
		this.agentService.detail(actor, id, 0);
		AgentTraceDTO trace = this.jooqAgentRunRepository.trace(actor, id, requestId);
		LOG.debug("读取助手轨迹 requestId={} spans={}", trace.requestId(), trace.spans().size());
		return trace;
	}

	/**
	 * @param actor 当前用户
	 * @param id 本人助手
	 * @return 正式版本的调用和反馈统计
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AgentMetricsDTO metrics(AuthenticatedIdentity actor, String id) {
		this.agentService.detail(actor, id, 0);
		return this.jooqAgentRunRepository.metrics(actor, id);
	}

	/**
	 * @param actor 当前用户
	 * @param id 本人助手
	 * @param page 页码
	 * @param size 每页条数
	 * @return 试聊及正式运行摘要
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AgentRunSummaryDTO> list(AuthenticatedIdentity actor, String id, int page, int size) {
		PageRequest.validateSearch("", page, size);
		this.agentService.detail(actor, id, 0);
		return this.jooqAgentRunRepository.list(actor, id, page, size);
	}

	/**
	 * @param actor 当前主体
	 * @param id 本人助手标识
	 * @param release 发布版本
	 * @param page 页码
	 * @param size 每页条数
	 * @return 不含消息内容的会话列表
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AgentSessionDTO> sessions(AuthenticatedIdentity actor, String id, long release, int page,
			int size) {
		PageRequest.validateSearch("", page, size);
		published(actor, id, release);
		return this.jooqAgentRunRepository.sessions(actor, id, release, page, size);
	}

	/**
	 * @param actor 当前主体
	 * @param id 本人助手标识
	 * @param release 发布版本
	 * @param sessionId 正式会话
	 * @param page 页码
	 * @param size 每页条数
	 * @return 当前有权读取的会话内容与未留存提示
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AgentSessionTurnDTO> turns(AuthenticatedIdentity actor, String id, long release, String sessionId,
			int page, int size) {
		PageRequest.validateSearch("", page, size);
		var definition = published(actor, id, release);
		this.agentService.validate(actor, definition);
		return this.jooqAgentRunRepository.turns(actor, id, release, sessionId, page, size);
	}

	/**
	 * @param actor 当前主体
	 * @param id 本人助手标识
	 * @param release 发布版本
	 * @param sessionId 要清除留存正文的会话，模型停用后仍可操作
	 */
	@Transactional
	public void forget(AuthenticatedIdentity actor, String id, long release, String sessionId) {
		published(actor, id, release);
		this.jooqAgentRunRepository.forget(actor, id, release, sessionId);
	}

	/**
	 * @param actor 当前主体
	 * @param id 本人助手标识
	 * @param release 必须为正数，禁止退回工作稿
	 * @return 本人可访问的正式快照
	 */
	private AgentDefinitionDTO published(AuthenticatedIdentity actor, String id, long release) {
		if (release < 1)
			throw new BusinessException(422, "AGENT_SESSION_RELEASE", "请选择正式发布版本");
		return this.agentService.detail(actor, id, release).definition();
	}

	/**
	 * @param actor 当前用户
	 * @param id 本人助手
	 * @param requestId 正式答复标识
	 * @param helpful 本次评价
	 */
	@Transactional
	public void feedback(AuthenticatedIdentity actor, String id, String requestId, boolean helpful) {
		this.jooqAgentRunRepository.feedback(actor, id, requestId, helpful);
		LOG.debug("处理正式助手答复反馈");
	}

	/**
	 * 同一运行只允许绑定一个会话。重复调用也重新检查发布快照与动作，不复制提问、答复和参数。
	 * @param actor 发起人
	 * @param id 本人助手
	 * @param requestId 产生动作建议的正式调用
	 * @return 首次创建或已转入的本人会话
	 */
	@Transactional
	public ChatDetailDTO handoff(AuthenticatedIdentity actor, String id, String requestId) {
		var source = this.jooqAgentRunRepository.lock(actor, id, requestId);
		validateSource(actor, source);
		if (source.chatId() != null)
			return this.chatService.detail(actor, source.chatId());
		var chat = this.chatService.create(actor, "核对助手动作建议");
		this.jooqAgentRunRepository.bind(actor, id, requestId, chat.summary().id());
		LOG.info("助手动作建议已转入会话 release={} actionVersion={}", source.release(), source.actionVersion());
		return chat;
	}

	/**
	 * @param actor 请求主体
	 * @param chatId 当前会话
	 * @param action 已规范化的动作标识
	 * @param proposal 用户核对后的参数和依据
	 * @return 转入会话的原始依据已校验时为真，人工会话仍走原有依据校验
	 */
	boolean validateHandoff(AuthenticatedIdentity actor, String chatId, String action, ChatActionDTO proposal) {
		var association = this.jooqAgentRunRepository.source(actor, chatId);
		if (association.isEmpty())
			return false;
		this.agentAccess.require(actor, "aip:agent:read", "aip:agent:execute", "system:llm-provider:execute");
		var source = association.get();
		var definition = validateSource(actor, source);
		if (!source.actionId().equals(action) || source.actionVersion() != proposal.request().version()
				|| !definition.references().equals(proposal.references())) {
			LOG.warn("助手转入会话的动作、版本或依据发生变化 release={}", source.release());
			throw new BusinessException(409, "AGENT_SUGGESTION_CHANGED", "请按原建议的动作、版本和知识依据重新核对");
		}
		return true;
	}

	/**
	 * 复核发布状态、模型授权、动作可用性与当前版本、知识版本和集合授权。
	 * @param actor 请求主体
	 * @param source 首次建议固定的助手与动作版本
	 * @return 已复核的助手发布快照
	 */
	private AgentDefinitionDTO validateSource(AuthenticatedIdentity actor, AgentHandoffDTO source) {
		var definition = this.agentService.detail(actor, source.agentId(), source.release()).definition();
		this.agentService.validate(actor, definition);
		boolean allowed = definition.tools()
			.stream()
			.anyMatch(tool -> "ACTION".equals(tool.kind()) && source.actionId().equalsIgnoreCase(tool.refId())
					&& tool.version() == source.actionVersion());
		if (!allowed) {
			LOG.warn("助手动作建议不属于发布配置 release={} actionVersion={}", source.release(), source.actionVersion());
			throw new BusinessException(409, "AGENT_ACTION_SCOPE", "该建议不属于此助手版本");
		}
		return definition;
	}

}
