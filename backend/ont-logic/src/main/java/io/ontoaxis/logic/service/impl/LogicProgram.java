package io.ontoaxis.logic.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicArgumentDTO;
import io.ontoaxis.logic.dto.LogicBlockDTO;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicEvaluationDTO;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.dto.LogicStepDTO;
import io.ontoaxis.logic.enums.LogicArgumentKind;
import io.ontoaxis.logic.enums.LogicOperator;
import io.ontoaxis.logic.enums.LogicValueType;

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
			LogicValueType type = parse(LogicValueType.class, input.type());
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
		this.outputType = parse(LogicValueType.class, definition.outputType());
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
		LogicOperator operator = parse(LogicOperator.class, block.operator());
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
				LogicValueType type = parse(LogicValueType.class, argument.kind());
				types.add(type);
				arguments.add(new Argument(null, LogicValue.parse(type, argument.value(), budget)));
			}
		}
		budget.checkDepth(depth);
		LogicValueType resultType = LogicCalculation.resultType(operator, types);
		declare(variables, block.name(), new Variable(resultType, depth));
		this.steps.add(new Step(block.name(), operator, arguments));
	}

	/**
	 * @param variables 当前变量表
	 * @param name 唯一标识符
	 * @param variable 声明的类型及依赖深度
	 */
	private static void declare(Map<String, Variable> variables, String name, Variable variable) {
		if (name == null || !NAME.matcher(name).matches() || variables.putIfAbsent(name, variable) != null) {
			throw invalid("输入和计算块名称必须以字母开头，仅含字母、数字或下划线，最长 64 位且不能重复");
		}
	}

	/**
	 * @param <T> 允许的枚举类型
	 * @param type 运算或函数类型枚举
	 * @param value 严格区分大小写的标识
	 * @return 受支持的枚举值
	 */
	private static <T extends Enum<T>> T parse(Class<T> type, String value) {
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
	 * @param values 本次执行的全部输入
	 * @param debug 是否收集各步结果
	 * @param budget 当前调用的资源预算
	 * @return 最终结果及按需收集的计算步骤
	 */
	LogicEvaluationDTO evaluate(Map<String, String> values, boolean debug, LogicBudget budget) {
		if (values == null || !this.inputs.keySet().equals(values.keySet())) {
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
				result = LogicCalculation.evaluate(step.operator(), arguments, budget);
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
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record Step(String name, LogicOperator operator, List<Argument> arguments) {
	}

}
