package io.ontoaxis.aip.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import io.ontoaxis.aip.dto.AgentDefinitionDTO;
import io.ontoaxis.aip.dto.AgentDetailDTO;
import io.ontoaxis.aip.dto.AgentSummaryDTO;
import io.ontoaxis.aip.dto.AgentToolDTO;
import io.ontoaxis.aip.dto.AgentVariableDTO;
import io.ontoaxis.aip.repository.impl.JooqAgentRepository;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.aip.service.AgentReferences;
import io.ontoaxis.aip.service.PublishedAgentReader;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.service.LinkTypeReader;
import io.ontoaxis.object.service.ObjectEventFeed;
import io.ontoaxis.object.service.SavedObjectSetReader;
import io.ontoaxis.wiki.service.WikiService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chatbot Studio 助手管理。草稿可以不完整，只有校验过的最新保存版本才能发布。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AgentService implements PublishedAgentReader {

	private static final SafeLogger LOG = SafeLogger.getLogger(AgentService.class);

	private final JooqAgentRepository jooqAgentRepository;

	private final AgentAccess agentAccess;

	private final TextModelGateway textModelGateway;

	private final WikiService wikiService;

	private final SavedObjectSetReader savedObjectSetReader;

	private final AgentToolService agentToolService;

	private final ObjectEventFeed objectEventFeed;

	private final LinkTypeReader linkTypeReader;

	private final List<AgentReferences> references;

	/**
	 * @param jooqAgentRepository 助手目录和版本
	 * @param agentAccess 集合读取权限
	 * @param textModelGateway 已登记模型
	 * @param wikiService 生效知识版本
	 * @param savedObjectSetReader 固定集合版本
	 * @param agentToolService 运行时的工具权限和签名
	 * @param objectEventFeed 公开可见的对象属性
	 * @param linkTypeReader 关联类型与两端对象
	 * @param references 跨模块引用保护
	 */
	public AgentService(JooqAgentRepository jooqAgentRepository, AgentAccess agentAccess,
			TextModelGateway textModelGateway, WikiService wikiService, SavedObjectSetReader savedObjectSetReader,
			AgentToolService agentToolService, ObjectEventFeed objectEventFeed, LinkTypeReader linkTypeReader,
			List<AgentReferences> references) {
		this.references = List.copyOf(references);
		this.agentToolService = agentToolService;
		this.objectEventFeed = objectEventFeed;
		this.linkTypeReader = linkTypeReader;
		this.jooqAgentRepository = jooqAgentRepository;
		this.agentAccess = agentAccess;
		this.textModelGateway = textModelGateway;
		this.wikiService = wikiService;
		this.savedObjectSetReader = savedObjectSetReader;
	}

	/**
	 * @param actor 负责人
	 * @param q 名称、说明关键字
	 * @param recent 仅最近打开
	 * @param published 仅展示最新发布版本
	 * @param page 页码
	 * @param size 每页数量
	 * @return 本人助手目录
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AgentSummaryDTO> list(AuthenticatedIdentity actor, String q, boolean recent, boolean published,
			int page, int size) {
		PageRequest.validateSearch(q, page, size);
		if (q.indexOf(0) >= 0)
			throw invalid("搜索关键字不能包含空字符");
		LOG.trace("查询助手目录 recent={} page={} size={}", recent, page, size);
		return this.jooqAgentRepository.list(actor, q.strip(), recent, published, page, size);
	}

	/**
	 * @param actor 负责人
	 * @param id 助手标识
	 * @param page 页码
	 * @param size 每页数量
	 * @return 保存版本记录
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<AgentSummaryDTO> versions(AuthenticatedIdentity actor, String id, int page, int size) {
		PageRequest.validateSearch("", page, size);
		return this.jooqAgentRepository.versions(actor, id, page, size);
	}

	/**
	 * @param actor 负责人
	 * @param id 助手标识
	 * @param release 正式调用必须传正数，零仅供读取工作稿
	 * @return 完整配置
	 */
	public AgentDetailDTO detail(AuthenticatedIdentity actor, String id, long release) {
		if (release < 0)
			throw invalid("发布版本不能为负数");
		return this.jooqAgentRepository.detail(actor, id, release, release > 0);
	}

	/**
	 * @param actor 负责人
	 * @param id 助手标识
	 * @param release 发布版本，未指定传零
	 * @param version 保存记录，未指定传零
	 * @return 编辑器查看的修订
	 */
	public AgentDetailDTO inspect(AuthenticatedIdentity actor, String id, long release, long version) {
		if (version < 0 || release != 0 && version != 0)
			throw invalid("请指定单一有效版本");
		return version > 0 ? this.jooqAgentRepository.detail(actor, id, version, false) : detail(actor, id, release);
	}

	/**
	 * @param actor 负责人
	 * @param id 助手标识
	 */
	@Transactional
	public void open(AuthenticatedIdentity actor, String id) {
		this.jooqAgentRepository.open(actor, id);
		LOG.trace("打开个人助手 agentId={}", id);
	}

	/**
	 * @param actor 负责人
	 * @param id 助手标识，新建时为空
	 * @param version 预期工作版本
	 * @param definition 当前配置
	 * @param note 本次保存说明
	 * @return 保存结果
	 */
	@Transactional
	public AgentDetailDTO save(AuthenticatedIdentity actor, String id, long version, AgentDefinitionDTO definition,
			String note) {
		if (id == null ? version != 0 : version < 1)
			throw invalid("新建助手的版本必须为零，修改时请指定工作版本");
		checkDraft(definition);
		String key = this.jooqAgentRepository.save(actor, id, version, definition, note);
		LOG.info("保存助手配置 agentId={} version={}", key, version + 1);
		return detail(actor, key, 0);
	}

	/**
	 * @param actor 负责人
	 * @param id 助手标识
	 * @param version 预期工作版本
	 * @return 新的正式版本
	 */
	@Transactional
	public AgentDetailDTO publish(AuthenticatedIdentity actor, String id, long version) {
		var saved = detail(actor, id, 0);
		if (saved.summary().version() != version || !saved.summary().changed()) {
			LOG.warn("助手发布版本已变化 agentId={} version={}", id, version);
			throw new BusinessException(409, "AGENT_CONFLICT", "助手版本已变化或已经发布，请刷新后重试");
		}
		validate(actor, saved.definition(), true);
		this.jooqAgentRepository.publish(actor, id, version);
		LOG.info("发布助手 agentId={} version={}", id, version);
		return detail(actor, id, 0);
	}

	/**
	 * @param actor 负责人
	 * @param id 助手标识
	 * @param version 预期工作版本
	 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		this.jooqAgentRepository.reserve(actor, id, true);
		if (this.references.stream().anyMatch(reference -> reference.usesAgent(actor, id))) {
			LOG.warn("助手仍被已发布应用引用 agentId={}", id);
			throw new BusinessException(409, "AGENT_IN_USE", "已有发布应用或 AI 函数使用该助手，请先解除依赖");
		}
		this.jooqAgentRepository.delete(actor, id, version);
		LOG.info("删除助手 agentId={} version={}", id, version);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public Map<String, String> inputs(AuthenticatedIdentity actor, String id, long release) {
		if (release <= 0)
			throw invalid("请选择已发布的助手版本");
		this.jooqAgentRepository.reserve(actor, id, false);
		var definition = detail(actor, id, release).definition();
		validate(actor, definition);
		return definition.variables()
			.stream()
			.filter(v -> ("STRING".equals(v.kind()) && v.visible()) || !v.outputFrom().isEmpty()
					|| !v.citationFrom().isEmpty())
			.collect(Collectors.toUnmodifiableMap(AgentVariableDTO::name, AgentVariableDTO::objectTypeId));
	}

	/**
	 * @param actor 当前执行者
	 * @param definition 正式配置或试用配置，仅检查模型和上下文，不发出模型请求
	 */
	public void validate(AuthenticatedIdentity actor, AgentDefinitionDTO definition) {
		validate(actor, definition, false);
	}

	/**
	 * @param actor 当前执行者
	 * @param definition 待发布或运行的配置
	 * @param publishing 仅发布时锁定集合，避免与删除互相穿透
	 */
	private void validate(AuthenticatedIdentity actor, AgentDefinitionDTO definition, boolean publishing) {
		checkDraft(definition);
		if (definition.instructions().isBlank() || definition.providerId().isBlank() || definition.model().isBlank()
				|| definition.providerVersion() < 0)
			throw invalid("请填写系统指令并选择可用的模型");
		var variables = definition.variables()
			.stream()
			.collect(Collectors.toMap(AgentVariableDTO::name, Function.identity()));
		for (var tool : definition.tools()) {
			boolean allowed = switch (tool.kind()) {
				case "CLARIFY", "STATE" -> tool.refId().isEmpty() && tool.version() == 0;
				case "OBJECT", "LINK" -> !tool.refId().isBlank();
				case "FUNCTION", "CONTEXT_FUNCTION", "ACTION" -> !tool.refId().isBlank() && tool.version() > 0;
				default -> false;
			};
			if (!allowed)
				throw invalid("请核对工具引用及资源版本");
			checkTool(actor, tool, variables);
		}
		LOG.debug("核验助手配置 publishing={} references={} variables={} tools={}", publishing,
				definition.references().size(), definition.variables().size(), definition.tools().size());
		this.textModelGateway.open(definition.providerId(), definition.providerVersion(), definition.model(),
				definition.instructions());
		for (var ref : definition.references())
			this.wikiService.citation(actor, ref.id(), ref.release());
		var sets = definition.variables().stream().filter(v -> "OBJECT_SET".equals(v.kind())).toList();
		if (sets.isEmpty())
			return;
		if (sets.stream().anyMatch(v -> v.objectTypeId().isBlank() || v.setId().isBlank() || v.setVersion() < 1))
			throw invalid("请选择对象类型和已保存的集合版本");
		this.agentAccess.require(actor, "object:type:read", "object:instance:read", "object:set:read");
		if (publishing)
			sets.stream()
				.map(v -> v.setId().toLowerCase(Locale.ROOT))
				.distinct()
				.sorted()
				.forEach(id -> this.savedObjectSetReader.reserve(actor, id));
		for (var v : sets) {
			for (String source : List.of(v.outputFrom(), v.citationFrom())) {
				if (source.isEmpty())
					continue;
				boolean object = definition.tools()
					.stream()
					.anyMatch(tool -> "OBJECT".equals(tool.kind()) && source.equals(tool.name())
							&& tool.refId().equalsIgnoreCase(v.objectTypeId()));
				boolean context = sets.stream()
					.anyMatch(s -> source.equals(s.name()) && s.visible()
							&& s.objectTypeId().equalsIgnoreCase(v.objectTypeId()));
				if (!object && !context)
					throw invalid("回写来源必须是同一对象类型的查询工具或可见集合变量");
			}
			var saved = this.savedObjectSetReader.detail(actor, v.setId(), v.setVersion());
			var actual = saved.summary();
			if (actual.version() != v.setVersion() || !actual.typeId().equalsIgnoreCase(v.objectTypeId()))
				throw invalid("对象集合类型或版本已变化");
			if (!v.outputFrom().isEmpty() || !v.citationFrom().isEmpty())
				AgentToolService.checkWritebackRange(saved.query());
		}
	}

	/**
	 * 固定集合查询不携带类型，按函数签名核对类型后才允许把查询交给该函数。
	 * @param actor 运行人
	 * @param tool 声明的工具
	 * @param variables 按名称固定的变量
	 */
	private void checkTool(AuthenticatedIdentity actor, AgentToolDTO tool, Map<String, AgentVariableDTO> variables) {
		if ("FUNCTION".equals(tool.kind()) || "CONTEXT_FUNCTION".equals(tool.kind())) {
			for (var input : this.agentToolService.inputs(actor, tool)) {
				var variable = variables.get(input.name());
				if ("OBJECT_SET".equals(input.type())) {
					if (variable == null || !"OBJECT_SET".equals(variable.kind())
							|| !variable.objectTypeId().equalsIgnoreCase(input.typeId()))
						throw invalid("函数的对象集合参数必须绑定名称、类型均一致的集合变量");
				}
				else if (variable != null && !"STRING".equals(variable.kind()))
					throw invalid("函数普通参数不能绑定对象集合");
				else if ("CONTEXT_FUNCTION".equals(tool.kind()) && variable == null && !"question".equals(input.name()))
					throw invalid("检索函数需要同名变量或 question 参数");
			}
			return;
		}
		this.agentToolService.signature(actor, tool);
		if ("OBJECT".equals(tool.kind()))
			checkType(actor, tool.refId());
		else if ("LINK".equals(tool.kind())) {
			var link = this.linkTypeReader.detail(actor, tool.refId(), 0);
			if (tool.version() > 0 && link.version() != tool.version())
				throw invalid("关联类型已变化，请重新选择");
			checkType(actor, link.definition().sourceTypeId());
			checkType(actor, link.definition().targetTypeId());
		}
	}

	/**
	 * @param actor 当前主体
	 * @param id 对象类型或关联端点类型
	 */
	private void checkType(AuthenticatedIdentity actor, String id) {
		if (this.objectEventFeed.propertyTypes(actor, id).isEmpty())
			throw invalid("工具依赖的对象类型已不可用");
	}

	/** 历史答复未记录每一行的来源，不能仅依赖当前函数签名重用受限对象值。 */
	public void requireReusableAnswer(AuthenticatedIdentity actor, AgentDefinitionDTO definition) {
		var types = new java.util.HashSet<String>();
		for (var variable : definition.variables())
			if ("OBJECT_SET".equals(variable.kind()))
				types.add(variable.objectTypeId());
		for (var tool : definition.tools()) {
			if ("OBJECT".equals(tool.kind()))
				types.add(tool.refId());
			if ("LINK".equals(tool.kind())) {
				var link = this.linkTypeReader.detail(actor, tool.refId(), 0).definition();
				types.add(link.sourceTypeId());
				types.add(link.targetTypeId());
			}
		}
		if (types.stream().anyMatch(id -> this.objectEventFeed.restrictedHistory(actor, id)))
			throw new BusinessException(403, "AGENT_HISTORY_DENIED", "无法按当前对象权限复核旧答复，请重新发起运行");
	}

	/**
	 * @param definition 允许暂不绑定模型或工具的助手草稿
	 */
	private void checkDraft(AgentDefinitionDTO definition) {
		if (!Double.isFinite(definition.temperature()) || definition.temperature() < 0 || definition.temperature() > 1)
			throw invalid("温度必须在零至一之间");
		checkNames(Stream
			.concat(definition.variables().stream().map(AgentVariableDTO::name),
					definition.tools().stream().map(AgentToolDTO::name))
			.toList());
		checkNames(definition.references().stream().map(r -> r.id()).toList());
		for (var v : definition.variables()) {
			if ("STRING".equals(v.kind())) {
				if (!v.outputFrom().isEmpty() || !v.citationFrom().isEmpty() || !v.objectTypeId().isEmpty()
						|| !v.setId().isEmpty() || v.setVersion() != 0)
					throw invalid("字符串变量不能绑定对象集合");
			}
			else if (!"OBJECT_SET".equals(v.kind()) || !v.value().isEmpty())
				throw invalid("集合变量不能包含字符串值");
		}
	}

	/**
	 * @param values 变量与工具共用的斜线名称，或独立的知识标识
	 */
	private void checkNames(List<String> values) {
		var seen = new HashSet<String>();
		for (String value : values) {
			if (value.isBlank() || !value.equals(value.strip()) || value.chars().anyMatch(Character::isISOControl)
					|| !seen.add(value.toLowerCase(Locale.ROOT)))
				throw invalid("请检查变量和工具的名称或重复的知识引用");
		}
	}

	/**
	 * @param message 不包含用户输入的校验失败原因
	 * @return 未通过的配置项
	 */
	private BusinessException invalid(String message) {
		LOG.warn("助手配置校验未通过 reason={}", message);
		return new BusinessException(422, "AGENT_INVALID", message);
	}

}
