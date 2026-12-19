package io.ontoaxis.aip.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import io.ontoaxis.aip.dto.EvalModelDTO;
import io.ontoaxis.aip.dto.EvalSuggestionsDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 生成评估草稿。单次请求只向已注册模型发送用户确认的列和说明，不读取套件数据或执行建议。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class EvalSuggestionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(EvalSuggestionService.class);

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final String PROMPT = """
			根据 instructions 描述的业务生成简短、虚构的评估用例及最终输出评估器，覆盖典型与边界场景。
			只返回一个 JSON 对象，字段仅有 cases 和 metrics，均为数组，数量严格等于 caseCount 和 metricCount。
			每个用例仅有 name 和 values，values 的键必须恰好为 columns 中的列，值均为非空字符串。
			expectedColumns 是应根据输入推导的预期结果列，其余为输入。列名数组在消息中以 JSON 字符串编码。
			每个评估器仅有 name、matchMode、expectedColumn 和可选 threshold，expectedColumn 必须来自 expectedColumns。
			matchMode 选 EXACT（精确）、CONTAINS（包含）时不设 threshold，
			选 ROUGE1 时 threshold 为 0 到 1 的最小 F1，LEVENSHTEIN 为最大编辑距离整数。
			名字简明且不重复，不返回代码、链接、工具、额外字段或 Markdown。总计尽量少于 400 tokens。
			""";

	private final AgentAccess agentAccess;

	private final TextModelGateway textModelGateway;

	/**
	 * @param agentAccess 检查生成操作权限
	 * @param textModelGateway 注册模型及其使用限制
	 */
	public EvalSuggestionService(AgentAccess agentAccess, TextModelGateway textModelGateway) {
		this.agentAccess = agentAccess;
		this.textModelGateway = textModelGateway;
	}

	/**
	 * @param actor 当前用户
	 * @param model 已选注册模型
	 * @param columns 明确允许外发的列名
	 * @param expectedColumns 列中作为预期结果的子集
	 * @param instructions 业务描述及测试方向
	 * @param caseCount 用例数量
	 * @param metricCount 评估器数量
	 * @param confirmed 本轮发送确认
	 * @return 经规则校验的可选建议
	 */
	@Transactional(propagation = Propagation.NEVER)
	public EvalSuggestionsDTO suggest(AuthenticatedIdentity actor, EvalModelDTO model, List<String> columns,
			List<String> expectedColumns, String instructions, int caseCount, int metricCount, boolean confirmed) {
		EvalSuiteRules.requireSuggestionAuthor(this.agentAccess.evaluationPermissions(actor));
		if (!confirmed || columns.isEmpty() || columns.size() > 24
				|| columns.stream().anyMatch(c -> !EvalSuiteRules.name(c, 64))
				|| new HashSet<>(columns).size() != columns.size() || !columns.containsAll(expectedColumns)
				|| new HashSet<>(expectedColumns).size() != expectedColumns.size() || instructions.isBlank()
				|| instructions.length() > 1200 || instructions.indexOf(0) >= 0 || caseCount < 0 || caseCount > 3
				|| metricCount < 0 || metricCount > 2 || caseCount + metricCount == 0
				|| metricCount > 0 && expectedColumns.isEmpty())
			throw EvalSuiteRules.invalid("请核对列名、预期列、说明和生成数量，并确认本次发送");
		Map<String, String> input = Map.of("instructions", instructions, "columns", JSON.writeValueAsString(columns),
				"expectedColumns", JSON.writeValueAsString(expectedColumns), "caseCount", String.valueOf(caseCount),
				"metricCount", String.valueOf(metricCount));
		LOG.info("开始生成评估草稿 version={} columns={} cases={} metrics={}", model.providerVersion(), columns.size(),
				caseCount, metricCount);
		try {
			Function<Map<String, String>, String> generator = open(model);
			String reply = generator.apply(input);
			EvalSuiteRules.requireSuggestionAuthor(this.agentAccess.evaluationPermissions(actor));
			open(model);
			EvalSuggestionsDTO result = EvalSuggestions.parse(reply, columns, expectedColumns, caseCount, metricCount);
			LOG.info("生成评估草稿成功 cases={} metrics={}", result.cases().size(), result.metrics().size());
			return result;
		}
		catch (BusinessException failure) {
			LOG.warn("评估草稿生成失败 code={}", failure.code(), failure);
			throw failure;
		}
	}

	/** 注册版本、模型可用性和执行权限在请求前和返回前均需有效。 */
	private Function<Map<String, String>, String> open(EvalModelDTO model) {
		return this.textModelGateway.open(model.providerId(), model.providerVersion(), model.model(), PROMPT);
	}

}
