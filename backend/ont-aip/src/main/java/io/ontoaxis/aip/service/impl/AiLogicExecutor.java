package io.ontoaxis.aip.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.regex.Pattern;

import io.ontoaxis.aip.dto.AgentRunDTO;
import io.ontoaxis.aip.dto.AiLogicBlockDTO;
import io.ontoaxis.aip.dto.AiLogicDefinitionDTO;
import io.ontoaxis.aip.dto.AiLogicEditDTO;
import io.ontoaxis.aip.dto.AiLogicResultDTO;
import io.ontoaxis.aip.dto.AiLogicSetDTO;
import io.ontoaxis.aip.dto.AiLogicStepDTO;
import io.ontoaxis.llm.support.ModelUsage;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.aip.service.AgentFunctionGateway;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.SavedObjectSetDTO;
import io.ontoaxis.object.service.SavedObjectSetReader;
import io.ontoaxis.wiki.service.WikiService;
import io.ontoaxis.wiki.util.WikiPassages;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Service;

/**
 * 执行固定顺序的计算与本体模拟块。模型只能读取显式绑定的文本，返回值不能生成新步骤或改写资源引用。 发布检查与运行共用相同的签名和授权检查，外部调用不持有数据库事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AiLogicExecutor {

	private static final SafeLogger LOG = SafeLogger.getLogger(AiLogicExecutor.class);

	private static final ScopedValue<Boolean> ACTIVE = ScopedValue.newInstance();

	private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,63}");

	private static final Set<String> SCALARS = Set.of("STRING", "NUMBER", "BOOLEAN", "DATE");

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
		.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
		.build();

	private final AgentAccess agentAccess;

	private final TextModelGateway textModelGateway;

	private final AgentFunctionGateway agentFunctionGateway;

	private final AgentService agentService;

	private final FunctionRegistry functionRegistry;

	private final LogicCatalogReader logicCatalogReader;

	private final WikiService wikiService;

	private final AiLogicOntology ontology;

	private final SavedObjectSetReader sets;

	/**
	 * @param agentAccess 当前主体及资源操作权限
	 * @param textModelGateway 固定模型配置
	 * @param agentFunctionGateway 已启用的只读助手函数
	 * @param agentService 助手发布版本及工具依赖
	 * @param functionRegistry 只读确定性函数
	 * @param logicCatalogReader 固定函数签名
	 * @param sets 按固定版本读取集合条件
	 * @param ontology 本体动作及场景读取
	 * @param wikiService 版本化知识引用
	 */
	public AiLogicExecutor(AgentAccess agentAccess, TextModelGateway textModelGateway,
			AgentFunctionGateway agentFunctionGateway, AgentService agentService, FunctionRegistry functionRegistry,
			LogicCatalogReader logicCatalogReader, WikiService wikiService, AiLogicOntology ontology,
			SavedObjectSetReader sets) {
		this.sets = sets;
		this.ontology = ontology;
		this.agentAccess = agentAccess;
		this.textModelGateway = textModelGateway;
		this.agentFunctionGateway = agentFunctionGateway;
		this.agentService = agentService;
		this.functionRegistry = functionRegistry;
		this.logicCatalogReader = logicCatalogReader;
		this.wikiService = wikiService;
	}

	/**
	 * 校验全部步骤、固定版本及可调用范围，不向模型发送数据。
	 * @param actor 发布或运行主体
	 * @param definition 试跑或待发布定义
	 */
	public void validate(AuthenticatedIdentity actor, AiLogicDefinitionDTO definition) {
		if (definition.name().isBlank() || definition.inputs().size() > 12 || definition.blocks().isEmpty()
				|| definition.blocks().size() > 12)
			throw invalid("请填写名称，最多定义 12 个输入和 1 至 12 个步骤");
		Set<String> available = new HashSet<>();
		for (String input : definition.inputs())
			declare(available, input);
		int calls = 0;
		for (var block : definition.blocks()) {
			if (block.bindings().size() > 32 || !available.containsAll(block.bindings().values()))
				throw invalid("每步最多绑定 32 项，只能引用输入或此前步骤");
			declare(available, block.name());
			validateBlock(block);
			if (("AGENT".equals(block.kind()) || "LLM".equals(block.kind())) && ++calls > 4)
				throw invalid("每次运行最多包含四个模型或助手调用步骤");
		}
		if (!available.contains(definition.output())
				|| !Set.of("STRING", "BOOLEAN", "NUMBER", "JSON", "EDITS").contains(definition.outputType())
				|| ("EDITS".equals(definition.outputType())
						&& definition.blocks().stream().noneMatch(block -> "ACTION".equals(block.kind()))))
			throw invalid("请选择有效的输出变量和输出类型");
		checkReferences(actor, definition);
	}

	/**
	 * @param actor 已明确确认本轮外发范围的调用主体
	 * @param definition 从当前试跑或固定发布版本读取的定义
	 * @param inputs 仅包含声明的输入
	 * @param recheck 重新核验主资源和试跑或正式执行授权
	 * @return 所有检查完成后的步骤值及最终结果
	 */
	public AiLogicResultDTO executeDefinition(AuthenticatedIdentity actor, AiLogicDefinitionDTO definition,
			Map<String, String> inputs, Runnable recheck) {
		String requestId = UUID.randomUUID().toString();
		return executeDefinition(actor, definition, inputs, recheck, new AgentRunTrace(), requestId,
				new AiLogicOntology.Plan());
	}

	/**
	 * 保持节点和实际执行一一对应。未完成的节点记录失败，不返回部分计算结果。
	 * @param actor 调用主体
	 * @param definition 试跑或正式版本
	 * @param inputs 已提交的输入
	 * @param recheck 重新核对授权和版本
	 * @param trace 本次函数轨迹
	 * @param requestId 请求标识
	 * @return 节点结果和函数返回值
	 */
	AiLogicResultDTO executeDefinition(AuthenticatedIdentity actor, AiLogicDefinitionDTO definition,
			Map<String, String> inputs, Runnable recheck, AgentRunTrace trace, String requestId) {
		return executeDefinition(actor, definition, inputs, recheck, trace, requestId, new AiLogicOntology.Plan());
	}

	/** 正式运行可在轨迹完成后保留计划，其他调用随结果丢弃。 */
	AiLogicResultDTO executeDefinition(AuthenticatedIdentity actor, AiLogicDefinitionDTO definition,
			Map<String, String> inputs, Runnable recheck, AgentRunTrace trace, String requestId,
			AiLogicOntology.Plan plan) {
		if (ACTIVE.isBound())
			throw new BusinessException(409, "AI_LOGIC_NESTED", "不支持递归调用 AI 函数");
		return ScopedValue.where(ACTIVE, true).call(() -> {
			trace.call("CHECK", "输入与依赖校验", check -> {
				if (!inputs.keySet().equals(new HashSet<>(definition.inputs()))
						|| inputs.values().stream().anyMatch(value -> invalidText(value, 2000)))
					throw invalid("请按输入声明填写参数，每项最多 2000 个字符");
				recheck.run();
				validate(actor, definition);
				check.inputs = definition.inputs();
				return null;
			});
			int initial = plan.edits().size();
			Map<String, String> values = new LinkedHashMap<>(inputs);
			List<AiLogicStepDTO> steps = new ArrayList<>();
			for (AiLogicBlockDTO block : definition.blocks()) {
				long start = System.nanoTime();
				String value = trace.call(block.kind(), block.name(), node -> {
					Map<String, String> bound = new LinkedHashMap<>();
					block.bindings().forEach((key, variable) -> bound.put(key, values.get(variable)));
					node.inputs = java.util.stream.Stream
						.concat(bound.keySet().stream(), block.sets().keySet().stream())
						.sorted()
						.toList();
					String text = evaluate(actor, block, bound, trace, plan);
					if (invalidText(text, 8192))
						throw invalid("步骤返回内容无效或超过 8192 个字符");
					node.output = text.length() + " 字符";
					return text;
				});
				long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
				steps.add(new AiLogicStepDTO(block.name(), block.kind(), value, elapsed));
				values.put(block.name(), value);
				LOG.debug("AI 函数步骤完成 requestId={} step={} kind={} elapsedMs={}", requestId, steps.size(), block.kind(),
						elapsed);
				trace.call("CHECK", block.name() + " · 权限复核", check -> {
					recheck.run();
					checkReferences(actor, definition);
					return null;
				});
			}
			return trace.call("OUTPUT", "输出校验", node -> {
				this.ontology.verify(actor, plan);
				node.inputs = List.of(definition.output());
				List<AiLogicEditDTO> edits = plan.edits().stream().skip(initial).toList();
				String output = values.get(definition.output());
				if ("EDITS".equals(definition.outputType()))
					output = JSON.writeValueAsString(edits);
				else
					checkOutput(definition.outputType(), output);
				node.output = definition.outputType() + " · " + output.length() + " 字符";
				return new AiLogicResultDTO(output, steps, requestId, edits, null);
			});
		});
	}

	/** 所有引用均按定义中保存的版本复核，包括已经生成中间值的上游步骤。 */
	private void checkReferences(AuthenticatedIdentity actor, AiLogicDefinitionDTO definition) {
		Set<String> preceding = new HashSet<>();
		for (var block : definition.blocks()) {
			String id = block.resourceId();
			long version = block.version();
			switch (block.kind()) {
				case "ACTION", "OBJECT_READ" -> {
					this.ontology.validate(actor, block, preceding);
					if ("ACTION".equals(block.kind()))
						preceding.add(block.name());
				}
				case "WIKI" -> this.wikiService.citation(actor, id, version);
				case "LLM" -> {
					this.agentAccess.require(actor, "system:llm-provider:execute");
					this.textModelGateway.open(id, version, block.model(), block.prompt());
				}
				case "FUNCTION" -> {
					this.agentAccess.require(actor, "logic:function:read", "logic:function:execute");
					var function = this.logicCatalogReader.detail(actor, id, version).definition();
					if (function.inputs()
						.stream()
						.anyMatch(input -> !SCALARS.contains(input.type()) && !"OBJECT_SET".equals(input.type())))
						throw invalid("函数仅支持标量和对象集合参数");
					Set<String> requiredSets = new HashSet<>();
					function.inputs()
						.stream()
						.filter(input -> "OBJECT_SET".equals(input.type()))
						.forEach(input -> requiredSets.add(input.name()));
					if (!requiredSets.equals(block.sets().keySet()))
						throw invalid("请逐项绑定函数所需的对象集合");
					Map<String, String> types = new LinkedHashMap<>();
					resolveSets(actor, block).forEach((name, set) -> types.put(name, set.summary().typeId()));
					Set<String> names = new HashSet<>(block.bindings().keySet());
					names.addAll(types.keySet());
					this.functionRegistry.validateInputs(actor, id, version, names, Map.of(), types);
				}
				case "AGENT" -> {
					this.agentAccess.require(actor, "aip:agent:read", "aip:agent:execute",
							"system:llm-provider:execute");
					var function = this.agentFunctionGateway.describe(actor, id, version);
					if (!function.enabled())
						throw new BusinessException(409, "AGENT_FUNCTION_DISABLED", "该版本未启用函数调用，请重新核对");
					if (function.release() != version || block.bindings()
						.keySet()
						.stream()
						.anyMatch(key -> !"question".equals(key) && !function.inputs().contains(key)))
						throw invalid("请检查助手函数版本及公开文本变量");
					this.agentService.validate(actor, this.agentService.detail(actor, id, version).definition());
				}
			}
		}
	}

	/** 仅执行服务端声明的块类型，条件块只选择前面已产生的值。 */
	private String evaluate(AuthenticatedIdentity actor, AiLogicBlockDTO block, Map<String, String> bound,
			AgentRunTrace trace, AiLogicOntology.Plan plan) {
		String id = block.resourceId();
		long version = block.version();
		return switch (block.kind()) {
			case "ACTION", "OBJECT_READ" -> this.ontology.evaluate(actor, plan, block, bound);
			case "VARIABLE" -> block.prompt();
			case "CONDITION" -> bound.get(bound.get("test").equals(block.prompt()) ? "yes" : "no");
			case "LLM" -> {
				Function<Map<String, String>, String> model = this.textModelGateway.open(id, version, block.model(),
						block.prompt());
				EvalSourceScope.recheck();
				yield trace.call("MODEL", block.model(), request -> {
					request.inputs = bound.keySet().stream().sorted().toList();

					String reply = ModelUsage.withUsage(trace::usage, () -> model.apply(Map.copyOf(bound)));
					if (reply != null)
						request.output = "答复 " + reply.length() + " 字符";
					return reply;
				});
			}
			case "FUNCTION" -> {
				if (block.sets().isEmpty())
					yield this.functionRegistry.execute(actor, id, version, bound, LogicCaller.AIP).value();
				Map<String, ObjectQueryDTO> queries = new LinkedHashMap<>();
				resolveSets(actor, block).forEach((name, set) -> queries.put(name, set.query()));
				yield this.functionRegistry.execute(actor, id, version, bound, LogicCaller.AIP, queries).value();
			}
			case "WIKI" -> {
				var article = this.wikiService.citation(actor, id, version).definition();
				String text = article.title() + "\n" + WikiPassages.withoutOriginal(article.body());
				yield text.length() <= 1800 ? text
						: text.substring(0, Character.isHighSurrogate(text.charAt(1799)) ? 1799 : 1800);
			}
			case "AGENT" -> {
				String question = bound.remove("question");
				if (question.isBlank() || question.length() > 2000
						|| bound.values().stream().anyMatch(value -> value.length() > 2000))
					throw invalid("请提供助手问题，问题和每个变量最多 2000 个字符");
				var input = new AgentRunDTO(UUID.randomUUID().toString(), UUID.randomUUID().toString(), version, null,
						question, List.of(), Map.copyOf(bound), true, false, Map.of(), false);
				yield trace.invokeAssistant(() -> this.agentFunctionGateway.invoke(actor, id, input).answer());
			}
			default -> throw invalid("请选择支持的步骤类型");
		};
	}

	/** 仅接受本人有权查询的保存版本，类型由仓储提供，不能由模型或调用参数替换。 */
	private Map<String, SavedObjectSetDTO> resolveSets(AuthenticatedIdentity actor, AiLogicBlockDTO block) {
		if (block.sets().isEmpty())
			return Map.of();
		this.agentAccess.require(actor, "object:type:read", "object:instance:read", "object:set:read");
		Map<String, SavedObjectSetDTO> setsByName = new LinkedHashMap<>();
		for (Map.Entry<String, AiLogicSetDTO> binding : block.sets().entrySet()) {
			AiLogicSetDTO reference = binding.getValue();
			if (reference.id() == null || reference.id().isBlank() || reference.id().length() > 64
					|| reference.version() <= 0)
				throw invalid("请选择已保存的集合版本");
			SavedObjectSetDTO set = this.sets.detail(actor, reference.id(), reference.version());
			if (set.summary().version() != reference.version())
				throw invalid("对象集合版本已变化");
			setsByName.put(binding.getKey(), set);
		}
		return setsByName;
	}

	private static void declare(Set<String> available, String name) {
		if (!NAME.matcher(name).matches() || !available.add(name))
			throw invalid("输入和步骤名称须为不重复的英文标识符，最多 64 个字符");
	}

	private static void validateBlock(AiLogicBlockDTO block) {
		var bindings = block.bindings();
		if (!block.sets().isEmpty() && (!"FUNCTION".equals(block.kind()) || block.sets().size() > 12
				|| block.sets().keySet().stream().anyMatch(bindings::containsKey)))
			throw invalid("请分别绑定函数的集合参数和普通参数");
		boolean local = block.resourceId().isEmpty() && block.version() == 0;
		boolean published = !block.resourceId().isBlank() && block.version() > 0 && block.prompt().isEmpty();
		boolean valid = switch (block.kind()) {
			case "VARIABLE" -> local && bindings.isEmpty();
			case "CONDITION" -> local && bindings.keySet().equals(Set.of("test", "yes", "no"));
			case "WIKI" -> published && bindings.isEmpty();
			case "FUNCTION", "ACTION" -> published;
			case "OBJECT_READ" -> !block.resourceId().isBlank() && block.version() > 0 && !block.prompt().isBlank()
					&& bindings.keySet().equals(Set.of("$objectId"));
			case "AGENT" -> published && bindings.containsKey("question");
			case "LLM" -> !block.resourceId().isBlank() && block.version() >= 0 && !block.prompt().isBlank()
					&& !block.model().isBlank()
					&& bindings.entrySet().stream().allMatch(e -> e.getKey().equals(e.getValue()));
			default -> false;
		};
		if (!valid || invalidText(block.prompt(), 4000) || (!"LLM".equals(block.kind()) && !block.model().isEmpty()))
			throw invalid("请核对步骤类型、资源版本、提示词及参数绑定");
	}

	/** 严格读取单个 JSON 值，禁止重复字段和尾随内容，不从模型文本中截取代码片段。 */
	private static void checkOutput(String type, String value) {
		if ("STRING".equals(type))
			return;
		if (value.isBlank())
			throw invalid("最终结果与声明的输出类型不匹配");
		try {
			var result = JSON.readTree(value);
			boolean valid = switch (type) {
				case "BOOLEAN" -> result.isBoolean();
				case "NUMBER" -> result.isNumber() && Double.isFinite(result.asDouble());
				case "JSON" -> !result.isMissingNode();
				default -> false;
			};
			if (valid)
				return;
		}
		catch (tools.jackson.core.JacksonException failure) {
			LOG.debug("AI 函数输出解析失败 type={} reason={}", type, failure.getClass().getSimpleName());
		}
		throw invalid("最终结果与声明的输出类型不匹配");
	}

	private static boolean invalidText(String text, int limit) {
		return text == null || text.length() > limit || text.indexOf(0) >= 0;
	}

	private static BusinessException invalid(String message) {
		return new BusinessException(422, "AI_LOGIC_INVALID", message);
	}

}
