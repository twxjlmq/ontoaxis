package io.ontoaxis.aip.service.impl;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.aip.dto.AgentEvalCaseDTO;
import io.ontoaxis.aip.dto.EvalCaseDTO;
import io.ontoaxis.aip.dto.EvalMetricDTO;
import io.ontoaxis.aip.dto.EvalSuiteDefinitionDTO;
import io.ontoaxis.aip.dto.EvalTargetDTO;
import io.ontoaxis.core.exception.BusinessException;

/**
 * 套件内按名称映射列，按从一开始的目标序号限定指标。校验完整定义后才能选择执行子集。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class EvalSuiteRules {

	private EvalSuiteRules() {
	}

	/** 生成独立草稿不需要访问已发布目标，保存套件时再次按实际目标检查编辑权限。 */
	static void requireSuggestionAuthor(Set<String> permissions) {
		if (!permissions.contains("system:llm-provider:execute") || !(permissions.contains("aip:agent:update")
				|| permissions.containsAll(List.of("aip:logic:read", "aip:logic:update"))))
			throw new BusinessException(403, "EVAL_SUGGEST_DENIED", "需要评估目标的编辑权限和模型使用权限");
	}

	/** 替换目标时必须同时具备旧目标和新目标类型的编辑权限。 */
	static void requireEdit(Collection<String> permissions, EvalSuiteDefinitionDTO suite) {
		for (var target : suite.targets()) {
			String prefix = "LOGIC".equals(target.kind()) ? "aip:logic:" : "aip:agent:";
			if (!permissions.contains(prefix + "read") || !permissions.contains(prefix + "update"))
				throw new BusinessException(403, "EVAL_SUITE_EDIT", "缺少测试目标的编辑权限");
		}
	}

	static BusinessException invalid(String message) {
		return new BusinessException(422, "EVAL_SUITE_INVALID", message);
	}

	/** 拒绝无声明的空列、重复名称以及越界的目标。 */
	static void check(EvalSuiteDefinitionDTO suite) {
		if (suite == null || !name(suite.name(), 100) || !bounded(suite.targets(), 1, 4)
				|| !bounded(suite.cases(), 1, 8) || !bounded(suite.metrics(), 0, 8))
			throw invalid("请设置名称、1 至 4 个目标、1 至 8 个用例及最多 8 个指标");
		var columns = suite.columns();
		if (columns.size() > 24 || columns.stream().anyMatch(key -> !name(key, 64))
				|| new HashSet<>(columns).size() != columns.size())
			throw invalid("套件最多 24 列，列名不能重复");
		Set<String> names = new HashSet<>();
		for (var target : suite.targets()) {
			if (!name(target.name(), 64) || !names.add(target.name())
					|| !("LOGIC".equals(target.kind()) || "AGENT".equals(target.kind()))
					|| !name(target.resourceId(), 64) || target.release() < 1 || target.bindings() == null
					|| target.bindings().size() > 12
					|| target.bindings()
						.entrySet()
						.stream()
						.anyMatch(e -> !name(e.getKey(), 64) || !name(e.getValue(), 64)))
				throw invalid("请检查目标名称、发布版本和列映射");
		}
		names.clear();
		for (var item : suite.cases()) {
			if (!name(item.name(), 64) || !names.add(item.name()) || item.values() == null || item.values().size() > 24
					|| !columns.containsAll(item.values().keySet())
					|| item.scenario() != null && !columns.containsAll(item.scenario().inputs().keySet())
					|| item.values()
						.entrySet()
						.stream()
						.anyMatch(e -> !name(e.getKey(), 64) || e.getValue() == null || e.getValue().length() > 2000
								|| e.getValue().indexOf(0) >= 0))
				throw invalid("用例名称须唯一，每例最多 24 列，每值最多 2000 字");
		}
		names.clear();
		names.add("隔离场景");
		for (var metric : suite.metrics()) {
			if (!name(metric.name(), 64) || !names.add(metric.name()) || !name(metric.matchMode(), 20)
					|| metric.block().length() > 64 || metric.expectedColumn().length() > 64
					|| (!metric.targets().isEmpty() && !selected(metric.targets(), suite.targets().size())))
				throw invalid("请检查指标名称、作用目标和判定方式");
			var g = metric.grader();
			if (g != null && (!name(g.resourceId(), 64) || g.version() < 0 || g.model().length() > 128
					|| g.rubric().length() > 2000 || g.bindings().size() > 32))
				throw invalid("请检查评估函数或模型裁判配置");
			if (!metric.goal()
					&& (metric.threshold() != null || Set.of("ROUGE1", "LEVENSHTEIN").contains(metric.matchMode())))
				throw invalid("数值指标请设置上限或下限");
		}
	}

	static boolean selected(List<Integer> numbers, int size) {
		return numbers != null && !numbers.isEmpty() && numbers.size() <= size
				&& new HashSet<>(numbers).size() == numbers.size()
				&& numbers.stream().allMatch(n -> n != null && n > 0 && n <= size);
	}

	private static boolean bounded(List<?> list, int min, int max) {
		return list != null && list.size() >= min && list.size() <= max
				&& list.stream().noneMatch(java.util.Objects::isNull);
	}

	static boolean name(String value, int max) {
		return value != null && !value.isBlank() && value.equals(value.strip()) && value.length() <= max
				&& value.chars().noneMatch(Character::isISOControl);
	}

	/** 只装配本次执行的测试值，拒绝相同列的多个来源。 */
	static Map<String, String> columns(EvalCaseDTO item, EvalScenario scenario) {
		if (scenario == null)
			return item.values();
		var values = new HashMap<>(item.values());
		scenario.inputs().forEach((key, value) -> {
			if (!name(key, 64) || !values.getOrDefault(key, "").isEmpty())
				throw invalid("场景输入与测试列重复");
			values.put(key, value);
		});
		if (values.size() > 24)
			throw invalid("包含场景输入后每例最多 24 列");
		return values;
	}

	static List<EvalMetricDTO> metrics(EvalSuiteDefinitionDTO suite, int number) {
		return suite.metrics().stream().filter(m -> m.targets().isEmpty() || m.targets().contains(number)).toList();
	}

	/** 套件指标沿用助手与 Logic 的同一评估器。 */
	static AgentEvalCaseDTO rule(EvalMetricDTO metric, Map<String, String> columns) {
		String expected = metric.expectedColumn().isEmpty() ? "" : columns.get(metric.expectedColumn());
		if (expected != null && expected.length() > 1000)
			throw invalid("预期文本最多 1000 字");
		if (expected == null)
			throw invalid("用例缺少指标指定的预期列");
		return new AgentEvalCaseDTO(metric.name(), expected, "", "", false, metric.matchMode(), metric.ignoreCase(),
				metric.ignoreWhitespace(), metric.threshold(), List.of(), "", 0, metric.grader(), null);
	}

	static Map<String, String> inputs(EvalTargetDTO target, Map<String, String> columns) {
		var inputs = new HashMap<String, String>();
		target.bindings().forEach((key, column) -> {
			var value = columns.get(column);
			if (value == null || "AGENT".equals(target.kind()) && value.isBlank() || value.length() > 2000)
				throw invalid("请为目标输入映射非空的用例列");
			inputs.put(key, value);
		});
		return inputs;
	}

}
