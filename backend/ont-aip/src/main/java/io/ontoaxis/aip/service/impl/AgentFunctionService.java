package io.ontoaxis.aip.service.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentDefinitionDTO;
import io.ontoaxis.aip.dto.AgentFunctionDTO;
import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.dto.AgentVariableDTO;
import io.ontoaxis.aip.repository.impl.JooqAgentRepository;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.aip.service.AgentFunctionGateway;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 单个发布版本独立控制函数调用。运行不持有数据库锁，以启用代次识别停用后重新启用的情况。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AgentFunctionService implements AgentFunctionGateway {

	private static final SafeLogger LOG = SafeLogger.getLogger(AgentFunctionService.class);

	private static final ScopedValue<Boolean> ACTIVE = ScopedValue.newInstance();

	private static final Set<String> READ_ONLY = Set.of("OBJECT", "LINK", "FUNCTION", "CONTEXT_FUNCTION", "CLARIFY");

	private final AgentAccess agentAccess;

	private final JooqAgentRepository jooqAgentRepository;

	private final AgentService agentService;

	private final AgentRunService agentRunService;

	/**
	 * @param agentAccess 当前调用者权限
	 * @param jooqAgentRepository 指定版本的启用状态
	 * @param agentService 助手配置及依赖校验
	 * @param agentRunService 统一运行入口
	 */
	public AgentFunctionService(AgentAccess agentAccess, JooqAgentRepository jooqAgentRepository,
			AgentService agentService, AgentRunService agentRunService) {
		this.agentAccess = agentAccess;
		this.jooqAgentRepository = jooqAgentRepository;
		this.agentService = agentService;
		this.agentRunService = agentRunService;
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AgentFunctionDTO describe(AuthenticatedIdentity actor, String id, long release) {
		this.agentAccess.require(actor, "aip:agent:read");
		var definition = published(actor, id, release);
		return new AgentFunctionDTO(release, this.jooqAgentRepository.functionEpoch(actor, id, release) > 0,
				inputs(definition));
	}

	/**
	 * 关闭调用不依赖模型、知识和工具仍然可用。
	 * @param actor 当前负责人
	 * @param id 助手标识
	 * @param release 正式发布版本
	 * @param enabled 是否允许函数调用
	 * @return 函数状态与签名
	 */
	@Transactional
	public AgentFunctionDTO configure(AuthenticatedIdentity actor, String id, long release, boolean enabled) {
		this.agentAccess.require(actor, "aip:agent:read", "aip:agent:publish");
		this.jooqAgentRepository.reserve(actor, id, true);
		var definition = published(actor, id, release);
		if (enabled) {
			this.agentAccess.require(actor, "system:llm-provider:execute");
			requireReadOnly(definition);
			this.agentService.validate(actor, definition);
		}
		this.jooqAgentRepository.configureFunction(actor, id, release, enabled);
		LOG.info("设置助手函数 agent={} release={} enabled={}", id, release, enabled);
		return new AgentFunctionDTO(release, enabled, inputs(definition));
	}

	@Override
	@Transactional(propagation = Propagation.NEVER)
	public AgentAnswerDTO invoke(AuthenticatedIdentity actor, String id, AgentRunDTO input) {
		if (ACTIVE.isBound())
			throw new BusinessException(409, "AGENT_FUNCTION_NESTED", "不支持在助手函数执行中再次调用助手函数");
		this.agentAccess.require(actor, "aip:agent:read", "aip:agent:execute", "system:llm-provider:execute");
		return ScopedValue.where(ACTIVE, true).call(() -> {
			AgentRunDTO confirmed = confirmedInput(input);
			return invokePublishedAgent(actor, id, confirmed);
		});
	}

	@Override
	public void requireReusableAnswer(AuthenticatedIdentity actor, String id, long release) {
		this.agentAccess.require(actor, "aip:agent:read", "aip:agent:execute", "system:llm-provider:execute");
		this.agentService.requireReusableAnswer(actor, published(actor, id, release));
	}

	@Override
	public AgentFunctionDTO validateForAutomation(AuthenticatedIdentity actor, String id, long release) {
		this.agentAccess.require(actor, "aip:agent:read", "aip:agent:execute", "system:llm-provider:execute");
		var definition = published(actor, id, release);
		if (this.jooqAgentRepository.functionEpoch(actor, id, release) == 0)
			throw disabled(release);
		requireReadOnly(definition);
		this.agentService.validate(actor, definition);
		return new AgentFunctionDTO(release, true, inputs(definition));
	}

	private AgentAnswerDTO invokePublishedAgent(AuthenticatedIdentity actor, String id, AgentRunDTO input) {
		long release = input.release();
		var definition = published(actor, id, release);
		long epoch = this.jooqAgentRepository.functionEpoch(actor, id, release);
		if (epoch == 0)
			throw disabled(release);
		requireReadOnly(definition);
		var names = inputs(definition);
		if (!names.containsAll(input.variables().keySet()))
			throw new BusinessException(422, "AGENT_FUNCTION_VARIABLE", "只能传入该版本向模型公开的文本变量");
		LOG.debug("调用助手函数 agent={} release={} epoch={}", id, release, epoch);
		Runnable checkEnabled = () -> {
			if (this.jooqAgentRepository.functionEpoch(actor, id, release) != epoch)
				throw disabled(release);
		};
		var answer = this.agentRunService.runAsFunction(actor, id, input, checkEnabled);
		checkEnabled.run();
		if (!answer.actionId().isEmpty() || !answer.parameters().isEmpty()
				|| !names.containsAll(answer.variables().keySet()))
			throw new BusinessException(409, "AGENT_FUNCTION_OUTPUT", "函数结果超出该版本允许的输出范围");
		return answer;
	}

	private AgentDefinitionDTO published(AuthenticatedIdentity actor, String id, long release) {
		if (release <= 0)
			throw new BusinessException(422, "AGENT_FUNCTION_RELEASE", "请选择已发布的助手版本");
		return this.agentService.detail(actor, id, release).definition();
	}

	private static List<String> inputs(AgentDefinitionDTO definition) {
		return definition.variables()
			.stream()
			.filter(v -> "STRING".equals(v.kind()) && v.visible())
			.map(AgentVariableDTO::name)
			.toList();
	}

	private static void requireReadOnly(AgentDefinitionDTO definition) {
		if (definition.tools().stream().anyMatch(tool -> !READ_ONLY.contains(tool.kind())))
			throw new BusinessException(422, "AGENT_FUNCTION_TOOL", "包含动作或状态变更工具的助手不能作为只读函数调用");
	}

	private static BusinessException disabled(long release) {
		LOG.warn("助手函数未启用或调用期间发生变更 release={}", release);
		return new BusinessException(409, "AGENT_FUNCTION_DISABLED", "该版本未启用函数调用或启用状态已更改，请重新核对");
	}

	/** 跨模块调用不经过 HTTP 校验，冻结外发范围，禁止试用定义或隐式留存。 */
	private static AgentRunDTO confirmedInput(AgentRunDTO input) {
		if (input == null || !input.confirmed() || input.keepHistory() || input.definition() != null
				|| invalid(input.question(), 2000) || input.history() == null || input.history().size() > 3
				|| input.history()
					.stream()
					.anyMatch(h -> h == null || invalid(h.question(), 2000) || invalid(h.answer(), 8192))
				|| input.variables() == null || input.variables().size() > 24
				|| input.variables()
					.entrySet()
					.stream()
					.anyMatch(e -> invalid(e.getKey(), 64) || e.getValue() == null || e.getValue().length() > 2000)
				|| input.objectSets() == null || input.objectSets().size() > 20 || input.objectFields() == null
				|| input.objectFields().size() > 48)
			throw invalidInput();
		Map<String, List<String>> fields = new LinkedHashMap<>();
		input.objectFields().forEach((key, value) -> {
			if (invalid(key, 64) || value == null || value.size() > 10
					|| value.stream().anyMatch(field -> invalid(field, 128)))
				throw invalidInput();
			fields.put(key, List.copyOf(value));
		});
		return new AgentRunDTO(input.requestId(), input.sessionId(), input.release(), null, input.question(),
				List.copyOf(input.history()), Map.copyOf(input.variables()), true, input.nativeTools(),
				Map.copyOf(fields), false, Map.copyOf(input.objectSets()));
	}

	private static boolean invalid(String text, int length) {
		return text == null || text.isBlank() || text.length() > length || text.indexOf(0) >= 0;
	}

	private static BusinessException invalidInput() {
		return new BusinessException(422, "AGENT_FUNCTION_CONFIRM", "请核对发布版本、消息和外发范围，函数调用不支持保存对话");
	}

}
