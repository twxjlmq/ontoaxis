package io.ontoaxis.logic.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicArgumentDTO;
import io.ontoaxis.logic.dto.LogicBlockDTO;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicEvaluationDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.dto.LogicStepDTO;
import io.ontoaxis.logic.enums.LogicArgumentKind;
import io.ontoaxis.logic.enums.LogicInputType;
import io.ontoaxis.logic.enums.LogicOperator;
import io.ontoaxis.logic.enums.LogicValueType;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.service.ObjectSetReader;

/**
 * 按声明顺序解析变量、校验签名并固定计算步骤。每次试算使用独立变量表，整组断言共享解析结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class LogicProgram {

	private static final Pattern NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,63}");

	private static final SafeLogger LOG = SafeLogger.getLogger(LogicProgram.class);

	private final Map<String, LogicValueType> inputs = new LinkedHashMap<>();

	private final Map<String, String> sets = new LinkedHashMap<>();

	private final List<Step> steps = new ArrayList<>();

	private final LogicValueType outputType;

	/**
	 * @param definition 待验证的有序函数定义
	 * @param budget 本次调用共享的资源预算
	 */
	LogicProgram(LogicDefinitionDTO definition, LogicBudget budget) {
		if (definition == null || definition.inputs() == null || definition.blocks() == null
				|| definition.blocks().isEmpty() || definition.tests() == null) {
			throw invalid("请指定函数输入、测试列表和至少一个计算块");
		}
		if (definition.inputs().size() > 24 || definition.blocks().size() > 40 || definition.tests().size() > 20) {
			throw new BusinessException(413, "LOGIC_LIMIT", "函数输入、计算块或测试数量超限");
		}
		Map<String, Variable> variables = new HashMap<>();
		for (LogicInputDTO input : definition.inputs()) {
			if (input == null) {
				throw invalid("请输入有效参数定义");
			}
			if ("OBJECT_SET".equals(input.type())) {
				if (input.typeId() == null || input.typeId().isBlank() || input.typeId().length() > 64)
					throw invalid("请为对象集合选择对象类型");
				if (input.name() == null || !NAME.matcher(input.name()).matches() || variables.containsKey(input.name())
						|| this.sets.putIfAbsent(input.name(), input.typeId()) != null)
					throw invalid("请检查对象集合参数名称和唯一性");
				continue;
			}
			if (input.typeId() != null)
				throw invalid("只有对象集合允许指定对象类型");
			LogicValueType type = inputType(input.type());
			declare(variables, input.name(), new Variable(type, 0));
			this.inputs.put(input.name(), type);
		}
		for (LogicBlockDTO block : definition.blocks()) {
			budget.checkTime();
			try {
				addBlock(block, variables, budget);
			}
			catch (BusinessException ex) {
				throw atStep(this.steps.size() + 1, ex);
			}
		}
		for (String name : this.sets.keySet())
			if (this.steps.stream().noneMatch(step -> step.set() != null && step.set().input().equals(name)))
				throw invalid("请在集合计算块中使用已声明的对象集合");
		this.outputType = parseEnumValue(LogicValueType.class, definition.outputType());
		if (variables.get(this.steps.getLast().name()).type() != this.outputType) {
			throw invalid("最后一个计算块的结果类型与声明的返回类型不一致");
		}
	}

	/**
	 * @param block 待检查的计算块
	 * @param variables 已声明变量，成功后追加该块的结果变量
	 * @param budget 当前调用的资源预算
	 */
	private void addBlock(LogicBlockDTO block, Map<String, Variable> variables, LogicBudget budget) {
		if (block == null || block.arguments() == null || block.arguments().size() > 6) {
			throw invalid("请检查计算块和参数个数");
		}
		LogicOperator operator = parseEnumValue(LogicOperator.class, block.operator());
		if (operator == LogicOperator.SET_COUNT || operator == LogicOperator.SET_AGGREGATE_2D
				|| operator == LogicOperator.SET_AGGREGATE_3D) {
			LogicSetOperation set = LogicSetOperation.compile(operator, block.arguments(), this.sets, budget);
			budget.checkDepth(1);
			declare(variables, block.name(), new Variable(set.type(), 1));
			this.steps.add(new Step(block.name(), operator, List.of(), set));
			return;
		}
		List<LogicValueType> types = new ArrayList<>();
		List<Argument> arguments = new ArrayList<>();
		int depth = 1;
		for (LogicArgumentDTO argument : block.arguments()) {
			if (argument == null || argument.value() == null) {
				throw invalid("请指定每个参数的取值");
			}
			if (LogicArgumentKind.REF.name().equals(argument.kind())) {
				// 计算完当前块后才登记其变量，排除向前引用、递归和环形依赖。
				Variable variable = variables.get(argument.value());
				if (variable == null) {
					throw invalid("只能引用已声明的输入或前序计算块");
				}
				depth = Math.max(depth, variable.depth() + 1);
				types.add(variable.type());
				arguments.add(new Argument(argument.value(), null));
			}
			else {
				LogicValueType type = inputType(argument.kind());
				types.add(type);
				arguments.add(new Argument(null, LogicValue.parse(type, argument.value(), budget)));
			}
		}
		budget.checkDepth(depth);
		LogicValueType resultType = LogicCalculation.resultType(operator, types);
		declare(variables, block.name(), new Variable(resultType, depth));
		this.steps.add(new Step(block.name(), operator, arguments, null));
	}

	/**
	 * @param name 输入或常量的类型名称
	 * @return 可直接由调用方提供的值类型，排除只能由运算生成的聚合
	 */
	private static LogicValueType inputType(String name) {
		LogicInputType type = parseEnumValue(LogicInputType.class, name);
		if (type == LogicInputType.OBJECT_SET)
			throw invalid("对象集合不能通过常量构造");
		return LogicValueType.valueOf(type.name());
	}

	/**
	 * @param variables 当前变量表
	 * @param name 唯一标识符
	 * @param variable 声明的类型及依赖深度
	 */
	private void declare(Map<String, Variable> variables, String name, Variable variable) {
		if (name == null || this.sets.containsKey(name) || !NAME.matcher(name).matches()
				|| variables.putIfAbsent(name, variable) != null) {
			throw invalid("输入和计算块名称必须以字母开头，仅含字母、数字或下划线，最长 64 位且不能重复");
		}
	}

	/**
	 * @param <T> 允许的枚举类型
	 * @param type 运算或函数类型枚举
	 * @param value 严格区分大小写的标识
	 * @return 受支持的枚举值
	 */
	private static <T extends Enum<T>> T parseEnumValue(Class<T> type, String value) {
		if (value == null || value.length() > 64) {
			throw invalid("请指定支持的类型或运算");
		}
		try {
			return Enum.valueOf(type, value);
		}
		catch (IllegalArgumentException ex) {
			throw new BusinessException(422, "LOGIC_INVALID", "不支持指定的类型或运算", ex);
		}
	}

	/**
	 * @return 最终的返回类型，用于校验测试期望值
	 */
	LogicValueType outputType() {
		return this.outputType;
	}

	/**
	 * @param actor 当前执行人
	 * @param reader 查询服务
	 * @param budget 当前调用的预算
	 */
	void validateSets(AuthenticatedIdentity actor, ObjectSetReader reader, LogicBudget budget) {
		for (Step step : this.steps) {
			if (step.set() != null) {
				budget.checkTime();
				step.set().validate(reader, actor);
			}
		}
	}

	/**
	 * @param values 本次执行的全部普通输入，编辑器还传入集合搜索词
	 * @param actor 当前执行人
	 * @param reader 查询服务
	 * @param queries Workshop 或 Automate 传入集合查询，编辑器传 null 表示使用参数中的搜索词
	 * @param debug 是否收集各步结果
	 * @param budget 当前调用的资源预算
	 * @return 最终结果及按需收集的计算步骤
	 */
	LogicEvaluationDTO evaluate(Map<String, String> values, boolean debug, LogicBudget budget,
			AuthenticatedIdentity actor, ObjectSetReader reader, Map<String, ObjectQueryDTO> queries) {
		Map<String, ObjectQueryDTO> actualSets = queries;
		if (queries == null) {
			actualSets = new HashMap<>();
			for (String name : this.sets.keySet()) {
				String search = values == null ? null : values.get(name);
				if (search == null || search.length() > 128 || search.indexOf(0) >= 0)
					throw invalid("请提供集合搜索词，可留空，最长 128 字符");
				budget.consume(search.length());
				actualSets.put(name, new ObjectQueryDTO(search, List.of(), "", false, 1, 1));
			}
		}
		int expected = this.inputs.size() + (queries == null ? this.sets.size() : 0);
		if (values == null || values.size() != expected || !values.keySet().containsAll(this.inputs.keySet())
				|| !actualSets.keySet().equals(this.sets.keySet())
				|| actualSets.values().stream().anyMatch(java.util.Objects::isNull)) {
			throw invalid("请提供全部已声明的输入，不能缺少或增加参数");
		}
		Map<String, LogicValue> variables = new HashMap<>();
		for (Map.Entry<String, LogicValueType> input : this.inputs.entrySet()) {
			try {
				variables.put(input.getKey(), LogicValue.parse(input.getValue(), values.get(input.getKey()), budget));
			}
			catch (BusinessException ex) {
				throw new BusinessException(ex.status(), ex.code(),
						"第 " + (variables.size() + 1) + " 个输入：" + ex.getMessage(), ex);
			}
		}
		List<LogicStepDTO> trace = new ArrayList<>();
		for (int index = 0; index < this.steps.size(); index++) {
			Step step = this.steps.get(index);
			long start = System.nanoTime();
			budget.checkTime();
			List<LogicValue> arguments = step.arguments()
				.stream()
				.map(arg -> arg.literal() != null ? arg.literal() : variables.get(arg.reference()))
				.toList();
			LogicValue result;
			try {
				result = step.set() == null ? LogicCalculation.evaluate(step.operator(), arguments, budget)
						: step.set().execute(reader, actor, actualSets.get(step.set().input()), budget);
				budget.consume(result.text().length());
			}
			catch (BusinessException ex) {
				throw atStep(index + 1, ex);
			}
			variables.put(step.name(), result);
			long elapsedUs = TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - start);
			LOG.trace("函数块执行完成 step={} operator={} elapsedUs={}", index + 1, step.operator(), elapsedUs);
			if (debug) {
				trace.add(new LogicStepDTO(step.name(), result.type().name(), result.text(), elapsedUs));
			}
		}
		return new LogicEvaluationDTO(variables.get(this.steps.getLast().name()).text(), List.copyOf(trace));
	}

	/**
	 * @param number 从 1 起算的步骤序号
	 * @param ex 计算或类型错误
	 * @return 补充出错位置的原类别异常
	 */
	private static BusinessException atStep(int number, BusinessException ex) {
		return new BusinessException(ex.status(), ex.code(), "第 " + number + " 个计算块：" + ex.getMessage(), ex);
	}

	/**
	 * @param message 不含调用数据的错误提示
	 * @return 定义或参数错误
	 */
	private static BusinessException invalid(String message) {
		return new BusinessException(422, "LOGIC_INVALID", message);
	}

	/**
	 * 已声明的变量。
	 *
	 * @param type 静态类型
	 * @param depth 到当前变量的最长路径，输入为零
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record Variable(LogicValueType type, int depth) {
	}

	/**
	 * 参数绑定，引用与常量有且只有一项非空。
	 *
	 * @param reference 变量名
	 * @param literal 常量值
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record Argument(String reference, LogicValue literal) {
	}

	/**
	 * 已校验的计算步骤。
	 *
	 * @param name 结果变量
	 * @param operator 内置运算
	 * @param arguments 参数绑定
	 * @param set 仅集合计算块持有已校验的查询计划
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record Step(String name, LogicOperator operator, List<Argument> arguments, LogicSetOperation set) {
	}

}
