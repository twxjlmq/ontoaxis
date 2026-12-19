package io.ontoaxis.logic.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.function.Function;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.config.LogicProperties;
import io.ontoaxis.logic.dto.LogicAssertionDTO;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicEvaluationDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.dto.LogicTestDTO;
import io.ontoaxis.logic.enums.LogicValueType;
import io.ontoaxis.logic.service.LogicDraftValidator;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.service.ObjectSetReader;

import org.springframework.stereotype.Service;

/**
 * 受限的函数执行入口。集合计算通过对象模块读取授权聚合，所有调用共享并发和资源限制。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class LogicEngine implements LogicDraftValidator {

	private static final SafeLogger LOG = SafeLogger.getLogger(LogicEngine.class);

	private final LogicProperties limits;

	private final Semaphore slots;

	private final ObjectSetReader reader;

	/**
	 * @param limits 服务端资源限制
	 * @param reader 授权集合查询
	 */
	public LogicEngine(LogicProperties limits, ObjectSetReader reader) {
		this.reader = reader;
		this.limits = limits;
		this.slots = new Semaphore(limits.maxConcurrency());
	}

	/**
	 * 校验声明、引用、常量、计算路径和返回类型。
	 * @param actor 当前执行人
	 * @param definition 函数定义
	 */
	@Override
	public void validate(AuthenticatedIdentity actor, LogicDefinitionDTO definition) {
		executeWithBudget(budget -> {
			new LogicProgram(definition, budget).validateSets(actor, this.reader, budget);
			return null;
		});
	}

	/**
	 * 校验已发布签名和已知值。动态参数在实际调用时由相同的解析器检查。
	 * @param actor 当前执行人
	 * @param setTypes 对象集合参数及其类型
	 * @param definition 已发布定义
	 * @param names 调用方绑定的全部输入名
	 * @param constants 发布时可知的常量输入
	 */
	void validateInputs(AuthenticatedIdentity actor, LogicDefinitionDTO definition, Set<String> names,
			Map<String, String> constants, Map<String, String> setTypes) {
		if (names.size() != definition.inputs().size() || !names.containsAll(constants.keySet())
				|| !names.containsAll(setTypes.keySet()))
			throw new BusinessException(422, "LOGIC_INVALID", "参数绑定与已发布的函数不匹配");
		executeWithBudget(budget -> {
			for (LogicInputDTO input : definition.inputs()) {
				if (!names.contains(input.name()))
					throw new BusinessException(422, "LOGIC_INVALID", "请绑定函数的全部输入");
				if ("OBJECT_SET".equals(input.type())) {
					if (!input.typeId().equals(setTypes.get(input.name())) || constants.containsKey(input.name()))
						throw new BusinessException(422, "LOGIC_INVALID", "请绑定与函数参数同类型的对象集合");
					continue;
				}
				if (setTypes.containsKey(input.name()))
					throw new BusinessException(422, "LOGIC_INVALID", "普通参数不能绑定对象集合");
				if (constants.containsKey(input.name()))
					LogicValue.parse(LogicValueType.valueOf(input.type()), constants.get(input.name()), budget);
			}
			if (!setTypes.isEmpty())
				new LogicProgram(definition, budget).validateSets(actor, this.reader, budget);
			return null;
		});
	}

	/**
	 * 运行一次函数。
	 * @param actor 当前执行人
	 * @param sets 来自调用方快照的集合查询，Logic 直接执行时为 null
	 * @param definition 函数定义
	 * @param inputs 声明的全部输入
	 * @param debug 试算时收集各个计算块的中间值
	 * @return 最终值和可选的步骤明细
	 */
	LogicEvaluationDTO evaluate(AuthenticatedIdentity actor, Map<String, ObjectQueryDTO> sets,
			LogicDefinitionDTO definition, Map<String, String> inputs, boolean debug) {
		return executeWithBudget(budget -> {
			LogicProgram program = new LogicProgram(definition, budget);
			return program.evaluate(inputs, debug, budget, actor, this.reader, sets);
		});
	}

	/**
	 * 使用同一计算计划依次断言。单条测试的输入或算术错误不影响后续样例，资源错误终止整组。
	 * @param actor 当前执行人
	 * @param definition 待测定义及样例
	 * @return 按定义顺序排列的断言结果
	 */
	List<LogicAssertionDTO> test(AuthenticatedIdentity actor, LogicDefinitionDTO definition) {
		return executeWithBudget(budget -> {
			LogicProgram program = new LogicProgram(definition, budget);
			List<LogicAssertionDTO> results = new ArrayList<>();
			for (LogicTestDTO sample : definition.tests()) {
				budget.checkTime();
				if (sample == null || sample.name() == null || sample.name().isBlank()
						|| sample.name().length() > 100) {
					throw new BusinessException(422, "LOGIC_INVALID", "请填写有效的测试名称");
				}
				try {
					String expected = expectedValue(program.outputType(), sample.expected(), budget);
					String actual = program.evaluate(sample.inputs(), false, budget, actor, this.reader, null).value();
					boolean passed = expected.equals(actual);
					results.add(new LogicAssertionDTO(sample.name(), passed, actual, passed ? "通过" : "结果与预期不一致"));
				}
				catch (BusinessException ex) {
					if (!"LOGIC_INVALID".equals(ex.code()) && !"LOGIC_CALCULATION".equals(ex.code())) {
						throw ex;
					}
					LOG.debug("函数样例无法计算 sample={} code={} reason={}", results.size() + 1, ex.code(), ex.getMessage());
					results.add(new LogicAssertionDTO(sample.name(), false, "", ex.getMessage()));
				}
			}
			return List.copyOf(results);
		});
	}

	/**
	 * @param type 声明的返回类型
	 * @param expected 测试期望值
	 * @param budget 整组断言共享的预算
	 * @return 普通值规范化后比较，聚合逐字比较试算生成的规范 JSON，不接受外部聚合作为计算输入
	 */
	private static String expectedValue(LogicValueType type, String expected, LogicBudget budget) {
		if (type == LogicValueType.AGGREGATION_2D || type == LogicValueType.AGGREGATION_3D) {
			if (expected == null) {
				throw new BusinessException(422, "LOGIC_INVALID", "请提供期望的聚合结果");
			}
			budget.consume(expected.length());
			return expected;
		}
		return LogicValue.parse(type, expected, budget).text();
	}

	/**
	 * @param <T> 调用结果类型
	 * @param execution 在共享预算内执行的校验或计算
	 * @return 调用结果
	 * @throws BusinessException 超过并发数、执行时限或资源限额
	 */
	private <T> T executeWithBudget(Function<LogicBudget, T> execution) {
		if (!this.slots.tryAcquire()) {
			LOG.warn("函数执行并发数已达上限 maxConcurrency={}", this.limits.maxConcurrency());
			throw new BusinessException(429, "LOGIC_LIMIT", "函数执行繁忙，请稍后重试");
		}
		try {
			LogicBudget budget = new LogicBudget(this.limits, System::nanoTime);
			T result = execution.apply(budget);
			budget.checkTime();
			return result;
		}
		finally {
			this.slots.release();
		}
	}

}
