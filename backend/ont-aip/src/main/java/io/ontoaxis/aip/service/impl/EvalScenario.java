package io.ontoaxis.aip.service.impl;

import java.util.HashMap;
import java.util.ArrayList;
import io.ontoaxis.aip.dto.AiLogicEditDTO;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import io.ontoaxis.aip.dto.EvalScenarioChangeDTO;
import io.ontoaxis.aip.dto.EvalScenarioDTO;
import io.ontoaxis.aip.dto.EvalScenarioEditDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 一次目标调用的对象变更模拟。合成场景只解释输出指令，本体场景只采信服务端已模拟的动作。
 * <p>
 * 准备操作决定可映射的输入。预期和实际操作分别在准备状态的副本上执行，失败的操作序列没有部分结果。 每次调用独立准备，只有声明范围内的变更摘要可随评估结果保存。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class EvalScenario {

	private static final SafeLogger LOG = SafeLogger.getLogger(EvalScenario.class);

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
		.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
		.build();

	private static final int LIMIT = 12;

	private static final Pattern NAME = Pattern.compile("[\\p{L}0-9_-]{1,64}");

	private static final Pattern OBJECT = Pattern.compile(NAME.pattern() + "/" + NAME.pattern());

	private static final Set<String> FIELDS = Set.of("operation", "object", "properties");

	private final Map<String, Map<String, String>> initial = new HashMap<>();

	private final Map<String, Set<String>> declared = new HashMap<>();

	private final List<EvalScenarioEditDTO> expected;

	private final boolean ontology;

	private final Map<String, String> inputs;

	private List<EvalScenarioChangeDTO> changes = List.of();

	/**
	 * 构建准备状态，预先验证期望序列可执行。
	 * @param definition 已检查条数的场景
	 */
	private EvalScenario(EvalScenarioDTO definition) {
		this.expected = definition.expected();
		this.ontology = "ONTOLOGY".equals(definition.mode());
		if (this.ontology) {
			if (!definition.setup().isEmpty() || !definition.inputs().isEmpty())
				throw invalid("本体场景使用函数动作和用例输入，不接受合成场景准备");
			this.inputs = Map.of();
			Set<String> names = new HashSet<>();
			for (EvalScenarioEditDTO edit : this.expected) {
				if (!Set.of("CREATE", "EDIT", "DELETE", "LINK", "UNLINK").contains(edit.operation())
						|| !edit.object().matches("[A-Za-z_][A-Za-z0-9_]{0,63}") || !names.add(edit.object())
						|| edit.properties().size() > LIMIT
						|| edit.properties()
							.entrySet()
							.stream()
							.anyMatch(entry -> !validProperty(entry.getKey()) || entry.getValue().length() > 2000
									|| entry.getValue().indexOf(0) >= 0))
					throw invalid("请核对本体操作、步骤名及预期属性");
			}
			return;
		}
		if (definition.mode() != null && !"SYNTHETIC".equals(definition.mode()))
			throw invalid("未知场景模式");
		for (EvalScenarioEditDTO step : definition.setup()) {
			applyScenarioEdit(this.initial, step, false);
		}
		this.inputs = resolveBindings(definition.inputs());
		simulate(this.expected, false);
	}

	/**
	 * @param definition 当前用例的合成场景
	 * @return 不与其他目标、用例或迭代共享状态的模拟器
	 * @throws BusinessException 操作、数量或属性引用无效
	 */
	static EvalScenario prepare(EvalScenarioDTO definition) {
		if (definition.setup().size() > LIMIT || definition.inputs().size() > LIMIT
				|| definition.expected().isEmpty() && definition.preparation() == null
				|| definition.preparation() != null && !"ONTOLOGY".equals(definition.mode())
				|| definition.expected().size() > LIMIT) {
			throw invalid("场景准备、输入及预期变更分别最多 12 项，仅配置本体准备函数时可省略预期变更");
		}
		return new EvalScenario(definition);
	}

	/**
	 * @return 仅包含用例明确选择的准备属性。
	 */
	Map<String, String> inputs() {
		return this.inputs;
	}

	/**
	 * @return 本次成功模拟的变更摘要，断言不匹配时仍可调试。
	 */
	List<EvalScenarioChangeDTO> changes() {
		return this.changes;
	}

	/**
	 * 对实际的有序编辑序列逐条应用，再精确比较操作、对象和变更属性，防止额外副作用被掩盖。
	 * @param actual 目标返回的单个 JSON 数组
	 * @return 完整操作序列与期望一致
	 * @throws BusinessException 输出格式错误或操作无法在准备状态中执行
	 */
	boolean evaluate(String actual) {
		if (this.ontology)
			throw output();
		this.changes = List.of();
		if (actual == null || actual.length() > 64000) {
			throw output();
		}
		JsonNode result;
		try {
			result = JSON.readTree(actual);
		}
		catch (JacksonException failure) {
			LOG.debug("场景变更解析失败 reason={}", failure.getClass().getSimpleName());
			throw output();
		}
		if (!result.isArray() || result.size() > LIMIT) {
			throw output();
		}
		List<EvalScenarioEditDTO> edits = result.valueStream().map(EvalScenario::parseScenarioEdit).toList();
		simulate(edits, true);
		this.changes = edits.stream().map(this::summary).toList();
		boolean passed = this.expected.equals(edits);
		LOG.debug("场景模拟完成 expected={} actual={} passed={}", this.expected.size(), edits.size(), passed);
		return passed;
	}

	/** 读取声明的步骤、效果及属性子集，额外动作和顺序差异都必须判为失败。 */
	boolean evaluateEdits(List<AiLogicEditDTO> edits) {
		if (!this.ontology)
			throw output();
		List<EvalScenarioChangeDTO> summaries = new ArrayList<>();
		boolean matches = edits.size() == this.expected.size();
		for (int i = 0; i < edits.size(); i++) {
			AiLogicEditDTO actual = edits.get(i);
			EvalScenarioEditDTO assertion = i < this.expected.size() ? this.expected.get(i) : null;
			boolean named = assertion != null && assertion.object().equals(actual.block());
			Map<String, String> properties = new HashMap<>(actual.after());
			properties.put("$objectId", actual.objectId());
			properties.put("$targetId", actual.targetId());
			properties.put("$linkId", actual.linkId());
			matches &= named && assertion.operation().equals(actual.effect())
					&& properties.entrySet().containsAll(assertion.properties().entrySet());
			summaries.add(new EvalScenarioChangeDTO(actual.effect(), named ? actual.block() : "",
					named ? assertion.properties().keySet().stream().filter(properties::containsKey).sorted().toList()
							: List.of()));
		}
		this.changes = List.copyOf(summaries);
		LOG.debug("本体场景断言完成 expected={} actual={} passed={}", this.expected.size(), edits.size(), matches);
		return matches;
	}

	/** 是否只允许来自真实动作服务的变更。 */
	boolean ontology() {
		return this.ontology;
	}

	/** 保留动作标识断言和普通属性，禁止任意扩展元数据。 */
	private boolean validProperty(String key) {
		return NAME.matcher(key).matches() || Set.of("$objectId", "$targetId", "$linkId").contains(key);
	}

	/**
	 * 仅解析已知字段及文本属性，避免隐式类型转换和未知指令。
	 * @param node 目标返回的一项变更
	 * @return 尚未应用的操作
	 */
	private static EvalScenarioEditDTO parseScenarioEdit(JsonNode node) {
		if (!node.isObject() || !node.propertyNames().equals(FIELDS) || !node.path("operation").isString()
				|| !node.path("object").isString() || !node.path("properties").isObject()
				|| node.path("properties").size() > LIMIT) {
			throw output();
		}
		Map<String, String> properties = new HashMap<>();
		node.path("properties").properties().forEach(field -> {
			if (!field.getValue().isString()) {
				throw output();
			}
			properties.put(field.getKey(), field.getValue().asString());
		});
		return new EvalScenarioEditDTO(node.path("operation").asString(), node.path("object").asString(), properties);
	}

	/**
	 * 仅可读取准备完成后依然存在的属性。
	 * @param bindings 用例列与形如 Order/1.status 的路径
	 * @return 可供目标绑定的输入
	 */
	private Map<String, String> resolveBindings(Map<String, String> bindings) {
		Map<String, String> values = new HashMap<>();
		bindings.forEach((column, path) -> {
			int separator = path.indexOf('.');
			if (column.isBlank() || column.length() > 64 || column.indexOf(0) >= 0 || separator <= 0) {
				throw invalid("请按 类型/标识.属性 绑定准备后的场景输入");
			}
			Map<String, String> object = this.initial.get(path.substring(0, separator));
			String name = path.substring(separator + 1);
			if (object == null || !object.containsKey(name)) {
				throw invalid("场景输入引用的对象或属性不存在");
			}
			values.put(column, object.get(name));
		});
		return Map.copyOf(values);
	}

	/**
	 * 每次仅复制对象索引。编辑时替换属性映射，不修改共享的准备属性。
	 * @param edits 同一来源的操作序列
	 * @param actual 是否来自目标的实际输出
	 */
	private void simulate(List<EvalScenarioEditDTO> edits, boolean actual) {
		Map<String, Map<String, String>> state = new HashMap<>(this.initial);
		for (EvalScenarioEditDTO step : edits) {
			applyScenarioEdit(state, step, actual);
		}
	}

	/**
	 * 创建不允许覆盖，修改和删除必须命中已存在的合成对象。
	 * @param state 当前模拟中的对象属性
	 * @param step 本次操作
	 * @param actual 目标输出不允许扩展摘要中的可见字段
	 */
	private void applyScenarioEdit(Map<String, Map<String, String>> state, EvalScenarioEditDTO step, boolean actual) {
		String object = step.object();
		Map<String, String> values = step.properties();
		if (object == null || !OBJECT.matcher(object).matches() || step.operation() == null || values.size() > LIMIT
				|| values.isEmpty() != "DELETE".equals(step.operation())
				|| values.keySet().stream().anyMatch(name -> !NAME.matcher(name).matches())
				|| values.values().stream().anyMatch(value -> value.length() > 2000 || value.indexOf(0) >= 0)) {
			throw actual ? output() : invalid("请检查场景对象标识、操作和文本属性，删除时属性必须为空");
		}
		boolean applied = switch (step.operation()) {
			case "CREATE" -> state.putIfAbsent(object, values) == null;
			case "EDIT" -> state.computeIfPresent(object, (key, current) -> {
				Map<String, String> updated = new HashMap<>(current);
				updated.putAll(values);
				return updated;
			}) != null;
			case "DELETE" -> state.remove(object) != null;
			default -> false;
		};
		if (!applied) {
			throw actual ? output() : invalid("场景操作无效，请确认创建前对象不存在、修改或删除前对象已创建");
		}
		if (!actual) {
			this.declared.computeIfAbsent(object, key -> new HashSet<>()).addAll(values.keySet());
		}
	}

	/**
	 * 仅按同一声明对象过滤属性名，禁止模型通过新对象标识或新属性名向历史写入业务值。
	 * @param edit 本次实际操作
	 * @return 用于查看历史的变更摘要
	 */
	private EvalScenarioChangeDTO summary(EvalScenarioEditDTO edit) {
		Set<String> known = this.declared.getOrDefault(edit.object(), Set.of());
		List<String> names = edit.properties()
			.keySet()
			.stream()
			.map(name -> known.contains(name) ? name : "***")
			.sorted()
			.toList();
		return new EvalScenarioChangeDTO(edit.operation(),
				this.declared.containsKey(edit.object()) ? edit.object() : "***", names);
	}

	/**
	 * @param reason 可公开的配置错误原因
	 * @return 运行前拒绝的场景配置错误
	 */
	private static BusinessException invalid(String reason) {
		return new BusinessException(422, "EVAL_SCENARIO_INVALID", reason);
	}

	/**
	 * @return 本次迭代的输出错误，不回显解析器异常或原文。
	 */
	private static BusinessException output() {
		return new BusinessException(422, "EVAL_SCENARIO_OUTPUT", "目标须返回可在准备状态下依次执行的 JSON 对象变更数组");
	}

}
