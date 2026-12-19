package io.ontoaxis.logic.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.logic.enums.LogicOperator;
import io.ontoaxis.logic.enums.LogicValueType;

import static io.ontoaxis.logic.enums.LogicValueType.AGGREGATION_2D;
import static io.ontoaxis.logic.enums.LogicValueType.AGGREGATION_3D;
import static io.ontoaxis.logic.enums.LogicValueType.BOOLEAN;
import static io.ontoaxis.logic.enums.LogicValueType.DATE;
import static io.ontoaxis.logic.enums.LogicValueType.NUMBER;
import static io.ontoaxis.logic.enums.LogicValueType.NUMBER_LIST;
import static io.ontoaxis.logic.enums.LogicValueType.STRING;
import static io.ontoaxis.logic.enums.LogicValueType.STRING_LIST;

/**
 * 纯计算规则。类型推断与执行均穷举内置运算，不解释用户提供的代码或表达式。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class LogicCalculation {

	/**
	 * 静态计算规则无需实例化。
	 */
	private LogicCalculation() {
	}

	/**
	 * @param op 当前块运算
	 * @param types 已解析的各参数类型
	 * @return 推断的结果类型
	 */
	static LogicValueType resultType(LogicOperator op, List<LogicValueType> types) {
		if (types.size() != op.arity()) {
			throw new BusinessException(422, "LOGIC_INVALID", op + " 需要 " + op.arity() + " 个参数");
		}
		LogicValueType first = types.getFirst();
		LogicValueType second = types.getLast();
		boolean list = first == NUMBER_LIST || first == STRING_LIST;
		LogicValueType result = switch (op) {
			case SET_COUNT, SET_AGGREGATE_2D, SET_AGGREGATE_3D -> throw new IllegalStateException("集合块须通过对象服务执行");
			case VALUE -> first;
			case ADD, SUBTRACT, MULTIPLY, DIVIDE, MIN, MAX, ROUND ->
				first == NUMBER && second == NUMBER ? NUMBER : null;
			case DAYS_BETWEEN -> first == DATE && second == DATE ? NUMBER : null;
			case ADD_DAYS -> first == DATE && second == NUMBER ? DATE : null;
			case EQ -> first == second ? BOOLEAN : null;
			case GT, GTE, LT, LTE ->
				first == second && (first == NUMBER || first == DATE || first == STRING) ? BOOLEAN : null;
			case AND, OR, NOT -> first == BOOLEAN && second == BOOLEAN ? BOOLEAN : null;
			case IF -> first == BOOLEAN && types.get(1) == types.get(2) ? types.get(1) : null;
			case CONCAT, UPPER, LOWER, TRIM -> first == STRING && second == STRING ? STRING : null;
			case FILTER_GT, FILTER_GTE, FILTER_LT, FILTER_LTE ->
				first == NUMBER_LIST && second == NUMBER ? NUMBER_LIST : null;
			case FILTER_EQ ->
				(first == NUMBER_LIST && second == NUMBER) || (first == STRING_LIST && second == STRING) ? first : null;
			case COUNT -> list ? NUMBER : null;
			case SUM, AVERAGE -> first == NUMBER_LIST ? NUMBER : null;
			case APPEND_NUMBER -> first == NUMBER_LIST && second == NUMBER ? NUMBER_LIST : null;
			case AGGREGATE_2D -> first == STRING_LIST && second == NUMBER_LIST ? AGGREGATION_2D : null;
			case AGGREGATE_3D ->
				first == STRING_LIST && types.get(1) == STRING_LIST && second == NUMBER_LIST ? AGGREGATION_3D : null;
		};
		if (result == null) {
			throw new BusinessException(422, "LOGIC_INVALID", op + " 参数类型不匹配");
		}
		return result;
	}

	/**
	 * @param op 已校验的运算
	 * @param args 与签名一致的参数
	 * @param budget 当前调用的资源预算
	 * @return 该块的规范化结果
	 */
	static LogicValue evaluate(LogicOperator op, List<LogicValue> args, LogicBudget budget) {
		LogicValue first = args.getFirst();
		LogicValue second = args.getLast();
		try {
			return switch (op) {
				case SET_COUNT, SET_AGGREGATE_2D, SET_AGGREGATE_3D -> throw new IllegalStateException("集合块须通过对象服务执行");
				case VALUE -> first;
				case ADD -> LogicValue.number(first.number().add(second.number()));
				case SUBTRACT -> LogicValue.number(first.number().subtract(second.number()));
				case MULTIPLY -> LogicValue.number(first.number().multiply(second.number()));
				case DIVIDE -> divide(first.number(), second.number());
				case MIN -> LogicValue.number(first.number().min(second.number()));
				case MAX -> LogicValue.number(first.number().max(second.number()));
				case ROUND -> {
					int scale = second.number().intValueExact();
					if (scale < 0 || scale > 18) {
						throw new BusinessException(422, "LOGIC_CALCULATION", "四舍五入的小数位数须在 0 到 18 之间");
					}
					yield LogicValue.number(first.number().setScale(scale, RoundingMode.HALF_UP));
				}
				case DAYS_BETWEEN ->
					LogicValue.number(BigDecimal.valueOf(ChronoUnit.DAYS.between(first.date(), second.date())));
				case ADD_DAYS -> LogicValue.date(first.date().plusDays(second.number().longValueExact()));
				case EQ -> LogicValue.bool(first.equals(second));
				case GT, GTE, LT, LTE -> LogicValue.bool(matches(op, first.text(), second));
				case AND -> LogicValue.bool(first.bool() && second.bool());
				case OR -> LogicValue.bool(first.bool() || second.bool());
				case NOT -> LogicValue.bool(!first.bool());
				case IF -> first.bool() ? args.get(1) : args.get(2);
				case CONCAT -> LogicValue.string(first.text() + second.text());
				case UPPER -> LogicValue.string(first.text().toUpperCase(Locale.ROOT));
				case LOWER -> LogicValue.string(first.text().toLowerCase(Locale.ROOT));
				case TRIM -> LogicValue.string(first.text().strip());
				case FILTER_GT, FILTER_GTE, FILTER_LT, FILTER_LTE, FILTER_EQ -> filter(op, first, second, budget);
				case COUNT -> LogicValue.number(BigDecimal.valueOf(first.items().size()));
				case SUM, AVERAGE -> aggregate(op, first, budget);
				case APPEND_NUMBER -> {
					budget.checkItems(first.items().size() + 1);
					List<String> values = new ArrayList<>(first.items());
					values.add(second.text());
					yield LogicValue.collection(NUMBER_LIST, values);
				}
				case AGGREGATE_2D, AGGREGATE_3D -> LogicValue.aggregation(args, budget);
			};
		}
		catch (ArithmeticException | DateTimeException ex) {
			throw new BusinessException(422, "LOGIC_CALCULATION", op + " 需要有效整数或计算结果超出范围", ex);
		}
	}

	/**
	 * @param amount 被除数
	 * @param divisor 非零除数
	 * @return 保留至多 18 位小数的四舍五入结果
	 */
	private static LogicValue divide(BigDecimal amount, BigDecimal divisor) {
		if (divisor.signum() == 0) {
			throw new BusinessException(422, "LOGIC_CALCULATION", "除数不能为零");
		}
		return LogicValue.number(amount.divide(divisor, 18, RoundingMode.HALF_UP));
	}

	/**
	 * @param op 标量或集合比较运算
	 * @param value 同型规范文本
	 * @param threshold 比较目标
	 * @return 该值是否满足比较条件
	 */
	private static boolean matches(LogicOperator op, String value, LogicValue threshold) {
		// 固定宽度 ISO 日期的字典顺序与时间顺序一致。
		int comparison = threshold.type() == NUMBER ? new BigDecimal(value).compareTo(threshold.number())
				: value.compareTo(threshold.text());
		return switch (op) {
			case GT, FILTER_GT -> comparison > 0;
			case GTE, FILTER_GTE -> comparison >= 0;
			case LT, FILTER_LT -> comparison < 0;
			case LTE, FILTER_LTE -> comparison <= 0;
			case FILTER_EQ -> comparison == 0;
			default -> throw new IllegalStateException("无对应比较运算");
		};
	}

	/**
	 * @param op 集合筛选运算
	 * @param list 待筛选集合
	 * @param threshold 比较目标
	 * @param budget 单次调用的资源限制
	 * @return 按输入顺序保留的元素
	 */
	private static LogicValue filter(LogicOperator op, LogicValue list, LogicValue threshold, LogicBudget budget) {
		List<String> selected = new ArrayList<>();
		for (String item : list.items()) {
			budget.checkTime();
			if (matches(op, item, threshold)) {
				selected.add(item);
			}
		}
		return LogicValue.collection(list.type(), selected);
	}

	/**
	 * @param op 求和或均值
	 * @param list 数值集合
	 * @param budget 单次调用的资源限制
	 * @return 聚合结果
	 */
	private static LogicValue aggregate(LogicOperator op, LogicValue list, LogicBudget budget) {
		BigDecimal sum = BigDecimal.ZERO;
		for (String item : list.items()) {
			budget.checkTime();
			sum = sum.add(new BigDecimal(item));
		}
		if (op == LogicOperator.SUM) {
			return LogicValue.number(sum);
		}
		if (list.items().isEmpty()) {
			throw new BusinessException(422, "LOGIC_CALCULATION", "空集合不能计算平均值");
		}
		return divide(sum, BigDecimal.valueOf(list.items().size()));
	}

}
