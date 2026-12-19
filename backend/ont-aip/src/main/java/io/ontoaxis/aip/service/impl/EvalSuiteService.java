package io.ontoaxis.aip.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import io.ontoaxis.aip.dto.EvalSuiteDTO;
import io.ontoaxis.aip.dto.EvalSuiteDefinitionDTO;
import io.ontoaxis.aip.dto.EvalSuiteResultDTO;
import io.ontoaxis.aip.dto.EvalSuiteRunDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 验证全部所选目标后串行执行。仅在读取定义与写入完整结果时开启短事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class EvalSuiteService {

	private static final SafeLogger LOG = SafeLogger.getLogger(EvalSuiteService.class);

	private final EvalSuiteEvaluator evaluator;

	private final EvalSuiteStorageService storage;

	private final AgentAccess access;

	/**
	 * @param evaluator 目标调用及指标判定
	 * @param storage 个人套件存储
	 * @param access 调用权限
	 */
	public EvalSuiteService(EvalSuiteEvaluator evaluator, EvalSuiteStorageService storage, AgentAccess access) {
		this.evaluator = evaluator;
		this.storage = storage;
		this.access = access;
	}

	/**
	 * @param actor 当前编辑人
	 * @param id 新建时为空
	 * @param version 期望版本
	 * @param definition 用户定义
	 * @return 当前套件
	 */
	public EvalSuiteDTO save(AuthenticatedIdentity actor, String id, long version, EvalSuiteDefinitionDTO definition) {
		EvalSuiteRules.check(definition);
		for (int number = 1; number <= definition.targets().size(); number++) {
			var target = definition.targets().get(number - 1);
			this.access.require(actor, "aip:agent:read",
					"LOGIC".equals(target.kind()) ? "aip:logic:update" : "aip:agent:update");
			this.evaluator.validate(actor, target, EvalSuiteRules.metrics(definition, number), definition.cases(),
					false, true);
		}
		return this.storage.save(actor, id, version, definition);
	}

	/**
	 * @param actor 当前运行人
	 * @param id 已保存套件
	 * @param version 用户确认的修订号
	 * @param confirmed 已确认目标外发
	 * @param graderConfirmed 另行确认裁判外发
	 * @param caseNumber 用例序号，零表示全部
	 * @param iterations 迭代次数
	 * @param targets 选中的目标序号
	 * @return 测试结果及轨迹标识
	 */
	@Transactional(propagation = Propagation.NEVER)
	public EvalSuiteRunDTO runEvaluationSuite(AuthenticatedIdentity actor, String id, long version, boolean confirmed,
			boolean graderConfirmed, int caseNumber, int iterations, List<Integer> targets) {
		var suite = this.storage.loadEvaluationSuite(actor, id);
		if (version != suite.version())
			throw new BusinessException(409, "EVAL_SUITE_STALE", "评估套件已变化，请重新确认");
		var definition = suite.definition();
		var cases = definition.cases();
		if (!confirmed || !EvalSuiteRules.selected(targets, definition.targets().size()) || caseNumber < 0
				|| caseNumber > cases.size() || iterations < 1 || iterations > 3
				|| targets.size() * (caseNumber == 0 ? cases.size() : 1) * iterations > 24)
			throw EvalSuiteRules.invalid("请选择有效目标、用例和迭代次数，确认外发且总执行次数不超过 24 次");
		var numbers = caseNumber == 0 ? IntStream.rangeClosed(1, cases.size()).boxed().toList() : List.of(caseNumber);
		var selected = numbers.stream().map(n -> cases.get(n - 1)).toList();
		for (int index : targets) {
			this.evaluator.validate(actor, definition.targets().get(index - 1),
					EvalSuiteRules.metrics(definition, index), selected, true, graderConfirmed);
		}
		var started = Instant.now();
		var results = new ArrayList<EvalSuiteResultDTO>();
		LOG.info("开始联合评估 suite={} version={} targets={} cases={} iterations={}", id, version, targets.size(),
				numbers.size(), iterations);
		for (int index : targets) {
			var target = definition.targets().get(index - 1);
			var metrics = EvalSuiteRules.metrics(definition, index);
			for (int number : numbers) {
				for (int iteration = 1; iteration <= iterations; iteration++) {
					this.access.require(actor, "aip:agent:read");
					results
						.add(this.evaluator.evaluate(actor, target, metrics, cases.get(number - 1), number, iteration));
				}
			}
		}
		for (int index : targets) {
			var target = definition.targets().get(index - 1);
			this.evaluator.validateTarget(actor, target, EvalSuiteRules.metrics(definition, index), true);
		}
		boolean fullSuite = caseNumber == 0 && targets.size() == definition.targets().size();
		var run = this.storage.append(actor, suite, started, results, fullSuite);
		LOG.info("联合评估完成 suite={} runId={} evaluations={}", id, run.id(), results.size());
		return run;
	}

}
