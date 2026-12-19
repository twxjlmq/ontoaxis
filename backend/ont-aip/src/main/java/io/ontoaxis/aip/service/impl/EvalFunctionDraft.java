package io.ontoaxis.aip.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicArgumentDTO;
import io.ontoaxis.logic.dto.LogicBlockDTO;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.dto.LogicTestDTO;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 只解析生成协议允许的标量计算与样例，签名由用户选择。运算类型推断和引用检查统一交给 Logic。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class EvalFunctionDraft {

	private static final SafeLogger LOG = SafeLogger.getLogger(EvalFunctionDraft.class);

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
		.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
		.build();

	private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,63}");

	private static final Set<String> OPERATORS = Set.of("VALUE", "ADD", "SUBTRACT", "MULTIPLY", "DIVIDE", "MIN", "MAX",
			"ROUND", "EQ", "GT", "GTE", "LT", "LTE", "AND", "OR", "NOT", "IF", "CONCAT", "UPPER", "LOWER", "TRIM");

	private static final Set<String> ARGUMENTS = Set.of("REF", "BOOLEAN", "NUMBER", "STRING");

	private EvalFunctionDraft() {
	}

	/** 禁止把模型提供的签名、动作、外部调用、发布选项或脚本带入定义。 */
	static LogicDefinitionDTO parse(String reply, String inputType, String outputType) {
		if (reply == null || reply.isBlank() || reply.length() > 8192)
			throw invalid();
		JsonNode root;
		try {
			root = JSON.readTree(reply);
		}
		catch (JacksonException failure) {
			LOG.debug("评估函数 JSON 解析失败 reason={}", failure.getClass().getSimpleName());
			throw invalid();
		}
		if (!root.propertyNames().equals(Set.of("code", "name", "description", "blocks", "tests")))
			throw invalid();
		List<LogicInputDTO> inputs = List.of(new LogicInputDTO("actual", inputType, "实测值"),
				new LogicInputDTO("expected", inputType, "参考值"));
		return new LogicDefinitionDTO(identifier(root.path("code")), name(root.path("name")),
				requireDraftText(root.path("description"), 1000), inputs, blocks(root.path("blocks")), outputType,
				tests(root.path("tests")));
	}

	/** 追踪实测值到最后一步的引用链，拒绝无论输入如何都直接返回固定分数的定义。 */
	private static List<LogicBlockDTO> blocks(JsonNode nodes) {
		if (!nodes.isArray() || nodes.isEmpty() || nodes.size() > 12)
			throw invalid();
		List<LogicBlockDTO> blocks = new ArrayList<>();
		Set<String> dependent = new HashSet<>(Set.of("actual"));
		for (JsonNode node : nodes) {
			String name = identifier(node.path("name"));
			String operator = requireDraftText(node.path("operator"), 32);
			JsonNode arguments = node.path("arguments");
			if (!node.propertyNames().equals(Set.of("name", "operator", "arguments")) || !OPERATORS.contains(operator)
					|| !arguments.isArray() || arguments.isEmpty() || arguments.size() > 3)
				throw invalid();
			List<LogicArgumentDTO> values = new ArrayList<>();
			for (JsonNode argument : arguments) {
				String kind = requireDraftText(argument.path("kind"), 16);
				if (!argument.propertyNames().equals(Set.of("kind", "value")) || !ARGUMENTS.contains(kind))
					throw invalid();
				String value = requireDraftText(argument.path("value"), 1000);
				values.add(new LogicArgumentDTO(kind, value));
				if ("REF".equals(kind) && dependent.contains(value))
					dependent.add(name);
			}
			blocks.add(new LogicBlockDTO(name, operator, List.copyOf(values)));
		}
		if (!dependent.contains(blocks.getLast().name()))
			throw invalid();
		return List.copyOf(blocks);
	}

	/** 测试输入只能使用声明的两个参数。断言是否成立由用户试跑和正式发布校验。 */
	private static List<LogicTestDTO> tests(JsonNode nodes) {
		if (!nodes.isArray() || nodes.isEmpty() || nodes.size() > 4)
			throw invalid();
		List<LogicTestDTO> tests = new ArrayList<>();
		Set<String> names = new HashSet<>();
		for (JsonNode node : nodes) {
			String name = name(node.path("name"));
			JsonNode inputs = node.path("inputs");
			if (!node.propertyNames().equals(Set.of("name", "inputs", "expected")) || !names.add(name)
					|| !inputs.propertyNames().equals(Set.of("actual", "expected")))
				throw invalid();
			tests.add(new LogicTestDTO(name,
					Map.of("actual", requireDraftText(inputs.path("actual"), 1000), "expected",
							requireDraftText(inputs.path("expected"), 1000)),
					requireDraftText(node.path("expected"), 1000)));
		}
		return List.copyOf(tests);
	}

	/** 函数和变量名称统一遵循 Logic API 标识符限制。 */
	private static String identifier(JsonNode node) {
		String value = requireDraftText(node, 64);
		if (!IDENTIFIER.matcher(value).matches())
			throw invalid();
		return value;
	}

	/** 展示名称不接受纯空白。 */
	private static String name(JsonNode node) {
		String value = requireDraftText(node, 100);
		if (!EvalSuiteRules.name(value, 100))
			throw invalid();
		return value;
	}

	/** 不对数字、布尔或空值进行隐式文本转换。 */
	private static String requireDraftText(JsonNode node, int limit) {
		if (!node.isString() || node.asString().length() > limit || node.asString().indexOf(0) >= 0)
			throw invalid();
		return node.asString();
	}

	/** 失败提示不拼接模型返回的未验证文本。 */
	private static BusinessException invalid() {
		return new BusinessException(422, "EVAL_FUNCTION_OUTPUT", "模型未返回有效的评估函数和测试，请调整要求后重新生成");
	}

}
