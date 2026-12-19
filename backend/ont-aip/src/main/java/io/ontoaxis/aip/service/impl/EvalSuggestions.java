package io.ontoaxis.aip.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.aip.dto.EvalCaseDTO;
import io.ontoaxis.aip.dto.EvalMetricDTO;
import io.ontoaxis.aip.dto.EvalSuggestionsDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 将模型返回的有限文本格式映射为评估草稿。拒绝未知字段，防止附带执行目标、外部裁判或本体操作。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class EvalSuggestions {

	private static final SafeLogger LOG = SafeLogger.getLogger(EvalSuggestions.class);

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
		.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
		.build();

	private EvalSuggestions() {
	}

	/** 先核对整个响应再构造建议，任何条目失败都不交付部分结果。 */
	static EvalSuggestionsDTO parse(String reply, List<String> columns, List<String> expectedColumns, int caseCount,
			int metricCount) {
		if (reply == null || reply.isBlank() || reply.length() > 8192)
			throw invalid();
		JsonNode root;
		try {
			root = JSON.readTree(reply);
		}
		catch (JacksonException error) {
			LOG.debug("生成评估草稿时模型响应无法解析 reason={}", error.getClass().getSimpleName());
			throw invalid();
		}
		if (!root.propertyNames().equals(Set.of("cases", "metrics")) || !root.path("cases").isArray()
				|| root.path("cases").size() != caseCount || !root.path("metrics").isArray()
				|| root.path("metrics").size() != metricCount)
			throw invalid();
		List<EvalCaseDTO> cases = new ArrayList<>();
		Set<String> names = new HashSet<>();
		for (JsonNode node : root.path("cases")) {
			String name = name(node, names);
			JsonNode values = node.path("values");
			if (!node.propertyNames().equals(Set.of("name", "values"))
					|| !values.propertyNames().equals(Set.copyOf(columns)))
				throw invalid();
			Map<String, String> row = new LinkedHashMap<>();
			for (String column : columns) {
				String value = requireSuggestionText(values.path(column));
				if (value.length() > (expectedColumns.contains(column) ? 1000 : 2000))
					throw invalid();
				row.put(column, value);
			}
			cases.add(new EvalCaseDTO(name, Map.copyOf(row), null));
		}
		names.clear();
		names.add("隔离场景");
		List<EvalMetricDTO> metrics = new ArrayList<>();
		for (JsonNode node : root.path("metrics")) {
			EvalMetricDTO metric = metric(node, expectedColumns, names);
			for (EvalCaseDTO item : cases)
				AgentEvalCriteria.validate(EvalSuiteRules.rule(metric, item.values()));
			metrics.add(metric);
		}
		return new EvalSuggestionsDTO(cases, metrics);
	}

	private static EvalMetricDTO metric(JsonNode node, List<String> expectedColumns, Set<String> names) {
		String name = name(node, names);
		String mode = requireSuggestionText(node.path("matchMode"));
		String column = requireSuggestionText(node.path("expectedColumn"));
		if (!expectedColumns.contains(column))
			throw invalid();
		Double threshold = null;
		if (Set.of("LEVENSHTEIN", "ROUGE1").contains(mode)) {
			if (!node.propertyNames().equals(Set.of("name", "matchMode", "expectedColumn", "threshold"))
					|| !node.path("threshold").isNumber())
				throw invalid();
			threshold = node.path("threshold").asDouble();
		}
		else if (!Set.of("EXACT", "CONTAINS").contains(mode)
				|| !node.propertyNames().equals(Set.of("name", "matchMode", "expectedColumn")))
			throw invalid();
		EvalMetricDTO metric = new EvalMetricDTO(name, "", mode, column, false, false, threshold, null, List.of(),
				true);
		// 单独生成评估器时没有用例值，仍通过现有规则校验阈值。
		AgentEvalCriteria.validate(EvalSuiteRules.rule(metric, Map.of(column, "sample")));
		return metric;
	}

	private static String name(JsonNode node, Set<String> names) {
		String name = requireSuggestionText(node.path("name"));
		if (!EvalSuiteRules.name(name, 64) || !names.add(name))
			throw invalid();
		return name;
	}

	private static String requireSuggestionText(JsonNode node) {
		if (!node.isString() || node.asString().isBlank() || node.asString().indexOf(0) >= 0)
			throw invalid();
		return node.asString();
	}

	private static BusinessException invalid() {
		return new BusinessException(422, "EVAL_SUGGEST_OUTPUT", "生成内容与列、数量或评估方式不匹配，请简化要求或减少生成数量");
	}

}
