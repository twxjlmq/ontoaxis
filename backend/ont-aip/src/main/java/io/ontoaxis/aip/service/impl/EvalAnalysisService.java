package io.ontoaxis.aip.service.impl;

import java.util.LinkedHashMap;
import java.util.Map;

import io.ontoaxis.aip.dto.AgentEvalRunDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 对持久化的失败指标作只读分析。模型不接收业务输入、用例原文、请求标识或提示词。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class EvalAnalysisService {

	private static final SafeLogger LOG = SafeLogger.getLogger(EvalAnalysisService.class);

	private static final String PROMPT = """
			按失败检查项或错误码归类，列出对应的用例和迭代。分别给出可核实的现象、可能原因和下一项排查建议。
			每行依次为状态、错误码、文本判定、工具判定、引用判定、评分、耗时毫秒、调用数。
			执行异常时不推断各检查项的语义。未给出业务文本，不要猜测回答内容、事实或具体提示词。中文纯文本作答。
			""";

	private final EvalHistoryService history;

	private final AgentAccess access;

	private final TextModelGateway models;

	/**
	 * @param history 评估历史
	 * @param access 目标资源和模型使用权限
	 * @param models 注册模型
	 */
	public EvalAnalysisService(EvalHistoryService history, AgentAccess access, TextModelGateway models) {
		this.history = history;
		this.access = access;
		this.models = models;
	}

	/**
	 * @param actor 调用人
	 * @param id 被测目标
	 * @param logic 由入口选择目标类型
	 * @param runId 固定评估运行
	 * @param providerId 模型提供商
	 * @param version 配置版本
	 * @param model 选用模型
	 * @param confirmed 本轮已明确确认外发范围
	 * @return 只读排查建议
	 */
	@Transactional(propagation = Propagation.NEVER)
	public String analyze(AuthenticatedIdentity actor, String id, boolean logic, String runId, String providerId,
			long version, String model, boolean confirmed) {
		if (!confirmed)
			throw new BusinessException(422, "EVAL_ANALYSIS_CONFIRM", "请确认本次失败分析的外发范围");
		var run = visible(actor, id, logic, runId);
		Map<String, String> issues = new LinkedHashMap<>();
		for (int index = 0; index < run.results().size(); index++) {
			var r = run.results().get(index);
			if ("PASSED".equals(r.status()))
				continue;
			int number = r.caseNumber() == null || r.caseNumber() == 0 ? index + 1 : r.caseNumber();
			String key = "用例 " + number + " 第 " + (r.iteration() == null ? 1 : r.iteration()) + " 次";
			issues.put(key, r.status() + " | " + r.errorCode() + " | " + r.answerMatched() + " | " + r.toolsMatched()
					+ " | " + r.citationMatched() + " | " + r.score() + " | " + r.elapsedMs() + " | " + r.modelCalls());
		}
		if (issues.isEmpty())
			throw new BusinessException(422, "EVAL_NO_FAILURE", "本次运行没有需要分析的失败");
		LOG.debug("准备评估失败分析 runId={} failed={}", run.id(), issues.size());
		String reply = this.models.open(providerId, version, model, PROMPT).apply(Map.copyOf(issues));
		visible(actor, id, logic, runId);
		this.models.open(providerId, version, model, PROMPT);
		if (reply == null || reply.isBlank() || reply.length() > 8192)
			throw new BusinessException(422, "EVAL_ANALYSIS_OUTPUT", "模型没有返回有效的分析建议");
		LOG.info("评估失败分析完成 runId={} count={}", run.id(), issues.size());
		return reply;
	}

	private AgentEvalRunDTO visible(AuthenticatedIdentity actor, String id, boolean logic, String runId) {
		String target = logic ? "aip:logic:" : "aip:agent:";
		this.access.require(actor, target + "read", target + "execute", "system:llm-provider:execute");
		return this.history.list(actor, id, logic, runId, 1, 1)
			.items()
			.stream()
			.findFirst()
			.orElseThrow(() -> new BusinessException(404, "EVAL_RUN_MISSING", "评估记录不存在或不可访问"));
	}

}
