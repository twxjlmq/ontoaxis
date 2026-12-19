package io.ontoaxis.aip.service.impl;

import java.util.HashMap;
import java.util.Locale;
import java.util.Set;
import java.util.List;
import java.util.regex.Pattern;

import com.google.re2j.PatternSyntaxException;
import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentEvalCaseDTO;
import io.ontoaxis.aip.dto.AgentSpanDTO;
import io.ontoaxis.aip.dto.AgentEvalResultDTO;
import io.ontoaxis.aip.dto.AgentStepDTO;
import io.ontoaxis.core.exception.BusinessException;

/**
 * 只读助手的确定性评估器。外发前校验所有配置，执行后只交付判定和数值指标。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class AgentEvalCriteria {

	private static final Set<String> TOOLS = Set.of("OBJECT", "LINK", "FUNCTION", "CLARIFY");

	private static final Set<String> CASE_FAILURES = Set.of("EVAL_GRADER_OUTPUT", "LOGIC_CALCULATION", "LOGIC_INVALID",
			"AI_LOGIC_INVALID", "AI_LOGIC_EDIT_INVALID", "ACTION_INVALID", "ACTION_FIELDS", "ACTION_KEY",
			"INVALID_OBJECT_PROPERTY", "ONTOLOGY_REFERENCE_INVALID", "ONTOLOGY_PLAN_INVALID", "AGENT_REPLY",
			"AGENT_BINDING", "MODEL_BUDGET", "AGENT_BUDGET", "AGENT_INPUT", "MODEL_INPUT");

	private static final Pattern WORD = Pattern.compile("\\p{IsHan}|[\\p{L}\\p{N}&&[^\\p{IsHan}]]+");

	private static final Pattern SPACE = Pattern.compile("(?U)\\s+");

	private AgentEvalCriteria() {
	}

	/** 资源权限和修订失效不能折算成普通的逐例评分错误。 */
	static boolean caseFailure(BusinessException error) {
		return error.status() >= 500 || error.status() == 422 && CASE_FAILURES.contains(error.code());
	}

	/** 按每个实际调用段计数。编码失败或在客户端超时的调用没有发往提供商。 */
	static int modelCalls(List<AgentSpanDTO> spans, AgentSpanDTO grader) {
		int calls = 0;
		for (var span : spans)
			if (sent(span))
				calls++;
		return calls + (grader != null && sent(grader) ? 1 : 0);
	}

	private static boolean sent(AgentSpanDTO span) {
		return ("MODEL".equals(span.kind()) || "JUDGE".equals(span.kind()))
				&& !Set.of("AGENT_INPUT", "MODEL_INPUT", "MODEL_BUDGET").contains(span.errorCode());
	}

	/**
	 * @param rule 已保存或待保存的用例
	 * @throws BusinessException 条件不合法、互相矛盾或没有检查项
	 */
	static void validate(AgentEvalCaseDTO rule) {
		var order = rule.toolOrder();
		var required = rule.requiredTool();
		var forbidden = rule.forbiddenTool();
		if (order.size() > 10 || order.stream().anyMatch(s -> s.isBlank() || s.length() > 128 || s.indexOf(0) >= 0)
				|| !required.isEmpty() && (required.equals(forbidden) || !order.isEmpty() && !order.contains(required))
				|| order.contains(forbidden))
			throw invalid("工具顺序与必须或禁止调用条件冲突");
		if (rule.citationPage() < 0 || rule.citationPage() > 999999
				|| rule.citationPage() > 0 && rule.citationId().isEmpty() || !rule.citationId().isEmpty()
						&& !rule.citationId().matches("(?i)[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}"))
			throw invalid("请指定有效的知识标识和引用页码");
		var expected = rule.expected();
		boolean external = Set.of("JUDGE", "FUNCTION").contains(rule.matchMode());
		if (external != (rule.grader() != null))
			throw invalid("评估器与判定方式不匹配");
		if (!external && !rule.matchMode().equals("NONE") && expected.isBlank())
			throw invalid("请填写预期文本");
		var threshold = rule.threshold();
		switch (rule.matchMode()) {
			case "CONTAINS", "EXACT", "JUDGE", "FUNCTION" -> {
			}
			case "NONE" -> {
				if (required.isEmpty() && forbidden.isEmpty() && order.isEmpty() && !rule.requireCitation()
						&& rule.citationId().isEmpty())
					throw invalid("请至少设置一项工具或引用检查");
			}
			case "REGEX" -> {
				if (expected.length() > 256)
					throw invalid("正则表达式不能超过 256 个字符");
				try {
					com.google.re2j.Pattern.compile(expected);
				}
				catch (PatternSyntaxException ex) {
					throw invalid("正则表达式不符合 RE2 语法");
				}
			}
			case "LEVENSHTEIN" -> {
				if (threshold == null || !Double.isFinite(threshold) || threshold < 0 || threshold > 1000
						|| threshold != Math.rint(threshold))
					throw invalid("最大编辑距离应为 0 至 1000 的整数");
			}
			case "ROUGE1" -> {
				if (threshold == null || !Double.isFinite(threshold) || threshold < 0 || threshold > 1
						|| !WORD.matcher(expected).find())
					throw invalid("请填写包含词语的预期文本及 0 到 1 的 F1 阈值");
			}
			default -> throw invalid("不支持的评估方式");
		}
	}

	/**
	 * @return 可向用户展示的规则错误
	 */
	private static BusinessException invalid(String message) {
		return new BusinessException(422, "AGENT_EVAL_INVALID", message);
	}

	/**
	 * @param rule 用例条件
	 * @param answer 本轮真实返回结果
	 * @param elapsed 本轮耗时
	 * @param number 用例序号
	 * @param iteration 迭代序号
	 * @return 不包含业务原文的判定
	 */
	static AgentEvalResultDTO evaluate(AgentEvalCaseDTO rule, AgentAnswerDTO answer, long elapsed, int number,
			int iteration) {
		return evaluate(rule, answer, elapsed, number, iteration, evaluateText(rule, answer.answer()), null);
	}

	/** 复用主动工具及引用判定，裁判模型调用独立于被测函数。 */
	static AgentEvalResultDTO evaluate(AgentEvalCaseDTO rule, AgentAnswerDTO answer, long elapsed, int number,
			int iteration, TextMatch match, AgentSpanDTO graderSpan) {
		var steps = new java.util.ArrayList<>(answer.steps().stream().map(AgentStepDTO::kind).toList());
		if (graderSpan != null)
			steps.add(graderSpan.kind());
		var tools = answer.steps().stream().filter(s -> TOOLS.contains(s.kind())).map(AgentStepDTO::name).toList();
		boolean selected = (rule.requiredTool().isEmpty() || tools.contains(rule.requiredTool()))
				&& (rule.forbiddenTool().isEmpty() || !tools.contains(rule.forbiddenTool()))
				&& (rule.toolOrder().isEmpty() || tools.equals(rule.toolOrder()));
		boolean citation = matchesCitation(rule, answer);

		int calls = (int) steps.stream().filter(kind -> "MODEL".equals(kind) || "JUDGE".equals(kind)).count();
		return new AgentEvalResultDTO(match.passed() && selected && citation ? "PASSED" : "FAILED", match.passed(),
				selected, citation, elapsed, calls, steps, answer.requestId(), number, iteration, match.score(), "",
				graderSpan);
	}

	/** 文本判定及可选数值分数。 */
	record TextMatch(boolean passed, Double score) {
	}

	/**
	 * @param rule 文本检查配置
	 * @param actual 在当前请求内使用的助手回答或函数块输出
	 * @return 判定和数值，不保留原文
	 */
	static TextMatch evaluateText(AgentEvalCaseDTO rule, String actual) {
		String expected = rule.expected();
		Double score = null;
		boolean text = switch (rule.matchMode()) {
			case "NONE" -> true;
			case "CONTAINS" -> actual.contains(expected);
			case "EXACT" -> normalize(actual, rule).equals(normalize(expected, rule));
			case "REGEX" -> com.google.re2j.Pattern.compile(expected).matcher(actual).matches();
			case "LEVENSHTEIN" -> {
				score = (double) distance(expected, actual);
				yield score <= rule.threshold();
			}
			case "ROUGE1" -> {
				score = rouge(expected, actual);
				yield score >= rule.threshold();
			}
			default -> throw invalid("不支持的评估方式");
		};
		return new TextMatch(text, score);
	}

	/** 按知识检索顺序核对同一条引用及其页码，避免把其他文档的同页当成命中。 */
	private static boolean matchesCitation(AgentEvalCaseDTO rule, AgentAnswerDTO answer) {
		if (rule.citationId().isEmpty())
			return !rule.requireCitation() || !answer.references().isEmpty() || !answer.objectCitations().isEmpty();
		var wiki = answer.steps().stream().filter(s -> "WIKI".equals(s.kind())).toList();
		for (int i = 0; i < answer.references().size(); i++) {
			if (rule.citationId().equalsIgnoreCase(answer.references().get(i).id())
					&& (rule.citationPage() == 0 || i < wiki.size() && wiki.get(i).page() == rule.citationPage()))
				return true;
		}
		return false;
	}

	/** 按用例的显式选项规范化文本。 */
	private static String normalize(String text, AgentEvalCaseDTO rule) {
		String value = Boolean.TRUE.equals(rule.ignoreWhitespace()) ? SPACE.matcher(text).replaceAll("") : text;
		return Boolean.TRUE.equals(rule.ignoreCase()) ? value.toLowerCase(Locale.ROOT) : value;
	}

	/** 按 Unicode 码点计算最小编辑次数。滚动数组只与期望文本长度有关。 */
	private static int distance(String expected, String actual) {
		int[] target = expected.codePoints().toArray();
		int[] row = java.util.stream.IntStream.rangeClosed(0, target.length).toArray();
		for (var it = actual.codePoints().iterator(); it.hasNext();) {
			int point = it.nextInt();
			int previous = row[0]++;
			for (int i = 1; i < row.length; i++) {
				int old = row[i];
				row[i] = Math.min(previous + (point == target[i - 1] ? 0 : 1), Math.min(old, row[i - 1]) + 1);
				previous = old;
			}
		}
		return row[target.length];
	}

	/** ROUGE-1 F1 按词频取交集。汉字逐字，其他语言按连续字母和数字切分。 */
	private static double rouge(String expected, String actual) {
		var counts = new HashMap<String, Integer>();
		int tokens = 0, matched = 0;
		var target = WORD.matcher(expected.toLowerCase(Locale.ROOT));
		while (target.find()) {
			counts.merge(target.group(), 1, Integer::sum);
			tokens++;
		}
		var output = WORD.matcher(actual.toLowerCase(Locale.ROOT));
		while (output.find()) {
			tokens++;
			String key = output.group();
			if (counts.getOrDefault(key, 0) > 0) {
				matched++;
				counts.merge(key, -1, Integer::sum);
			}
		}
		return tokens == 0 ? 0 : 2.0 * matched / tokens;
	}

}
