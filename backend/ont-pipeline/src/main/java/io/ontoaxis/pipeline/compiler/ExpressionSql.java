package io.ontoaxis.pipeline.compiler;

import java.util.List;
import java.util.Locale;

import io.ontoaxis.pipeline.dto.FlowExpressionDTO;
import io.ontoaxis.pipeline.dto.FlowFieldDTO;

import static io.ontoaxis.pipeline.compiler.RuleSql.invalid;
import static io.ontoaxis.pipeline.compiler.RuleSql.quote;

/**
 * 将单列结构化表达式编译为参数化 SQL。
 * <p>
 * 每棵树使用独立实例，按从左到右的顺序将常量追加到 {@link RuleSql} 的参数列表。 限制树的深度及项数，函数名和目标类型由已校验的分支选定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ExpressionSql {

	private final RuleSql rules;

	private int count;

	/**
	 * 为一个表达式建立独立的深度与项数计数环境。
	 * @param rules 当前输入列的解析和参数绑定规则
	 */
	ExpressionSql(RuleSql rules) {
		this.rules = rules;
	}

	/**
	 * 推导整棵表达式的结果类型并生成单列投影。
	 * @param expression 根表达式，引用已展开
	 * @return 带类型的单列查询片段
	 * @throws io.ontoaxis.core.exception.BusinessException 表达式不完整、超限或参数不匹配
	 */
	Value compile(FlowExpressionDTO expression) {
		return compile(expression, 1);
	}

	/**
	 * 递归检查参数个数和嵌套层数，再按参数顺序编译子项。
	 * @param expression 当前表达式
	 * @param depth 当前层数，根节点为一
	 * @return 当前子树的结果
	 */
	private Value compile(FlowExpressionDTO expression, int depth) {
		if (depth > 10 || ++this.count > 64)
			throw invalid("表达式最多 10 层、64 项");
		if (expression == null || expression.op() == null)
			throw invalid("请完整配置表达式");
		List<FlowExpressionDTO> args = expression.args() == null ? List.of() : expression.args();
		String op = expression.op();
		if ("CASE".equals(op))
			return branches(args, depth);
		int arity = switch (op) {
			case "COLUMN", "STRING", "NUMBER", "BOOLEAN" -> 0;
			case "REPLACE", "SUBSTR", "IF", "SPLIT_PART" -> 3;
			case "ARRAY_CONCAT", "CONCAT", "REGEXP_EXTRACT", "MOD", "POWER", "ADD", "SUBTRACT", "MULTIPLY", "DIVIDE",
					"DATE_ADD", "DATE_DIFF", "DATE_FORMAT", "AT_TIME_ZONE", "COALESCE", "EQ", "NE", "GT", "GE", "LT",
					"LE", "AND", "OR", "CONTAINS", "JSON_VALUE", "ELEMENT_AT", "SPLIT" ->
				2;
			default -> 1;
		};
		if (args.size() != arity)
			throw invalid("表达式参数个数错误，需要 " + arity + " 项");
		if (arity == 0)
			return leaf(op, expression.value());
		Value a = compile(args.getFirst(), depth + 1);
		if (arity == 1)
			return unary(op, a);
		Value b = compile(args.get(1), depth + 1);
		if (arity == 2)
			return binary(op, a, b);
		Value c = compile(args.getLast(), depth + 1);
		return switch (op) {
			case "IF" -> conditional("if", a.condition(), b, c);
			case "REPLACE" -> text(sqlFunction("replace", a.text(), b.text(), c.text()));
			case "SUBSTR" -> text(sqlFunction("substr", a.text(), b.integer(), c.integer()));
			case "SPLIT_PART" -> text(sqlFunction("split_part", a.text(), b.text(), c.integer()));
			default -> throw invalid("不支持该三元表达式");
		};
	}

	/**
	 * 按书写顺序绑定所有常量，再由末尾向前组合条件，确保命中第一个真值后短路。
	 * @param args 一至三组条件和值，末项为未命中时的值
	 * @param depth 当前层数
	 * @return 各分支类型统一的条件表达式
	 */
	private Value branches(List<FlowExpressionDTO> args, int depth) {
		if (args.size() < 3 || args.size() > 7 || args.size() % 2 == 0)
			throw invalid("多条件分支需要 1 至 3 个条件和默认值");
		var values = args.stream().map(item -> compile(item, depth + 1)).toList();
		Value result = values.getLast();
		for (int i = values.size() - 3; i >= 0; i -= 2) {
			Value value = values.get(i + 1);
			String type = commonType(value, result);
			String sql = "CASE WHEN " + values.get(i).condition() + " THEN " + value.sql + " ELSE " + result.sql
					+ " END";
			result = new Value(castSql(sql, type), type);
		}
		return result;
	}

	/**
	 * 解析列引用或绑定常量，按值的整数形式区分数值类型。
	 * @param op 列引用或常量类别
	 * @param value 输入列名或常量文本
	 * @return 经过引用校验的列或带类型的参数占位符
	 */
	private Value leaf(String op, String value) {
		if ("COLUMN".equals(op)) {
			FlowFieldDTO field = this.rules.find(value);
			return new Value(quote(field.name()), field.type().toLowerCase(Locale.ROOT));
		}
		String type = switch (op) {
			case "STRING" -> "varchar";
			case "NUMBER" -> value != null && value.matches("[+-]?\\d+") ? "bigint" : "double";
			case "BOOLEAN" -> "boolean";
			default -> throw invalid("未知的表达式参数");
		};
		String sql = this.rules.typedValue(new FlowFieldDTO("", type, ""), value);
		return "STRING".equals(op) ? text(sql) : new Value(sql, type);
	}

	/**
	 * 按一元函数所需的类型检查输入。
	 * @param op 函数或目标类型标识
	 * @param a 输入表达式
	 * @return 函数调用或显式类型转换
	 */
	private static Value unary(String op, Value a) {
		return switch (op) {
			case "TRIM", "LOWER", "UPPER" -> text(sqlFunction(op, a.text()));
			case "LENGTH" -> new Value(sqlFunction("length", a.text()), "bigint");
			case "ABS", "ROUND", "FLOOR", "CEIL" -> new Value(sqlFunction(op, a.number()), "double");
			case "YEAR", "MONTH", "DAY" -> new Value(sqlFunction(op, a.date()), "bigint");
			case "NOT" -> bool("NOT " + a.condition());
			case "IS_NULL" -> bool(a.sql + " IS NULL");
			case "NOT_NULL" -> bool(a.sql + " IS NOT NULL");
			case "ARRAY_LENGTH" -> {
				a.elementType();
				yield new Value(sqlFunction("cardinality", a.sql), "bigint");
			}
			case "VARCHAR" -> text(a.sql);
			case "BOOLEAN_CAST" -> a.cast("boolean");
			case "DATE", "DOUBLE", "BIGINT" -> a.cast(op.toLowerCase(Locale.ROOT));
			case "TIMESTAMP" -> a.cast("timestamp(3)");
			default -> throw invalid("不支持该表达式函数");
		};
	}

	/**
	 * 生成二元运算，除数为零时除法和取余返回空值，时区转换按 UTC 解读输入。
	 * @param op 二元运算标识
	 * @param a 第一个参数
	 * @param b 第二个参数
	 * @return 保留运算顺序的结果表达式
	 */
	private static Value binary(String op, Value a, Value b) {
		return switch (op) {
			case "EQ", "NE", "GT", "GE", "LT", "LE" -> {
				commonType(a, b);
				String sign = switch (op) {
					case "EQ" -> "=";
					case "NE" -> "<>";
					case "GT" -> ">";
					case "GE" -> ">=";
					case "LT" -> "<";
					default -> "<=";
				};
				yield bool(a.sql + " " + sign + " " + b.sql);
			}
			case "ARRAY_CONCAT" -> {
				if (!a.elementType().equals(b.elementType()))
					throw invalid("两个数组的元素类型必须一致");
				yield new Value(sqlFunction("concat", a.sql, b.sql), a.type);
			}
			case "CONCAT" -> text(sqlFunction("concat", a.text(), b.text()));
			case "REGEXP_EXTRACT" -> text(sqlFunction("regexp_extract", a.text(), b.text()));
			case "COALESCE" -> conditional("coalesce", null, a, b);
			case "CONTAINS" -> bool(sqlFunction("strpos", a.text(), b.text()) + " > 0");
			case "AND", "OR" -> bool(a.condition() + " " + op + " " + b.condition());
			case "MOD", "POWER" -> new Value(
					sqlFunction(op, a.number(), "MOD".equals(op) ? sqlFunction("nullif", b.number(), "0") : b.number()),
					"double");
			case "ADD", "SUBTRACT", "MULTIPLY", "DIVIDE" -> {
				String sign = switch (op) {
					case "ADD" -> "+";
					case "SUBTRACT" -> "-";
					case "MULTIPLY" -> "*";
					default -> "/";
				};
				String divisor = "DIVIDE".equals(op) ? sqlFunction("nullif", b.number(), "0") : b.number();
				yield new Value("(" + a.number() + " " + sign + " " + divisor + ")", "double");
			}
			case "DATE_ADD" -> new Value(sqlFunction("date_add", "'day'", a.integer(), b.date()), b.type);
			case "DATE_DIFF" -> new Value(sqlFunction("date_diff", "'day'", a.date(), b.date()), "bigint");
			case "DATE_FORMAT" -> text(sqlFunction("date_format", a.date(), b.text()));
			case "AT_TIME_ZONE" -> {
				String utc = sqlFunction("with_timezone", castSql(a.date(), "timestamp(3)"), "'UTC'");
				yield new Value(castSql(sqlFunction("at_timezone", utc, b.text()), "timestamp(3)"), "timestamp(3)");
			}
			case "JSON_VALUE" -> text(sqlFunction("json_extract_scalar", a.text(), b.text()));
			case "ELEMENT_AT" -> new Value(sqlFunction("element_at", a.sql, b.integer()), a.elementType());
			case "SPLIT" -> new Value(sqlFunction("split", a.text(), b.text()), "array(varchar)");
			default -> throw invalid("不支持该二元表达式");
		};
	}

	/**
	 * 统一条件分支或空值回退的返回类型。
	 * @param op 已选定的条件函数
	 * @param condition 布尔条件，空值表示使用空值回退
	 * @param a 真分支或优先值
	 * @param b 假分支或回退值
	 * @return 转换为共同类型的计算结果
	 */
	private static Value conditional(String op, String condition, Value a, Value b) {
		String type = commonType(a, b);
		String sql = condition == null ? sqlFunction(op, a.sql, b.sql) : sqlFunction(op, condition, a.sql, b.sql);
		return new Value(castSql(sql, type), type);
	}

	/**
	 * 校验比较操作和条件分支的类型兼容性。
	 * @param a 左侧值
	 * @param b 右侧值
	 * @return 两侧共同类型，不同数值类型统一为双精度
	 */
	private static String commonType(Value a, Value b) {
		if (a.isText() && b.isText())
			return "varchar";
		if (a.type.equals(b.type) && (a.type.equals("boolean") || a.isDate()))
			return a.type;
		a.number();
		b.number();
		return a.type.equals(b.type) ? a.type : "double";
	}

	/**
	 * 用括号保护组合条件的优先级。
	 * @param sql 编译后的布尔条件
	 * @return 可继续嵌套的条件
	 */
	private static Value bool(String sql) {
		return new Value("(" + sql + ")", "boolean");
	}

	/**
	 * 统一文本投影的长度口径。
	 * @param sql 待转为文本的表达式
	 * @return 无固定长度的文本表达式
	 */
	private static Value text(String sql) {
		return new Value(castSql(sql, "varchar"), "varchar");
	}

	/**
	 * 构造显式类型转换。
	 * @param sql 编译后的输入
	 * @param type 编译器选定或已校验的目标类型
	 * @return 转换后的 SQL 片段
	 */
	private static String castSql(String sql, String type) {
		return "CAST(" + sql + " AS " + type + ")";
	}

	/**
	 * 按实参顺序生成函数调用。
	 * @param name 编译器选定的函数名
	 * @param arguments 已编译的参数片段
	 * @return 单个函数调用的 SQL
	 */
	private static String sqlFunction(String name, String... arguments) {
		return name + "(" + String.join(", ", arguments) + ")";
	}

	/**
	 * 封装单列 SQL 与推导类型，供父表达式检查实参。
	 *
	 * @param sql 编译后的表达式，仅检查数组元素类型时可为空串
	 * @param type 对应的 Trino 类型
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record Value(String sql, String type) {

		/**
		 * 检查是否为可变长文本。
		 * @return 带宽度或不带宽度的文本均返回真
		 */
		boolean isText() {
			return this.type.matches("varchar(?:\\(\\d+\\))?");
		}

		/**
		 * 校验文本函数的参数。
		 * @return 保留原宽度的文本表达式
		 */
		String text() {
			if (!isText())
				throw invalid("表达式需要文本类型");
			return this.sql;
		}

		/**
		 * 判断是否能用于日期运算。
		 * @return 日期或不带时区的时间戳返回真
		 */
		boolean isDate() {
			return this.type.matches("date|timestamp(?:\\(\\d+\\))?");
		}

		/**
		 * 校验日期函数的输入。
		 * @return 原始日期或时间戳表达式
		 */
		String date() {
			if (!isDate())
				throw invalid("表达式需要日期或时间戳");
			return this.sql;
		}

		/**
		 * 校验过滤、拆分或逻辑运算的输入。
		 * @return 布尔表达式
		 */
		String condition() {
			if (!"boolean".equals(this.type))
				throw invalid("条件必须返回布尔值");
			return this.sql;
		}

		/**
		 * 将数值运算参数统一到双精度。
		 * @return 显式转换后的数值表达式
		 */
		String number() {
			RuleSql.numeric(new FlowFieldDTO("", this.type, ""));
			return castSql(this.sql, "double");
		}

		/**
		 * 检查偏移量和下标，拒绝非整数输入。
		 * @return 长整型参数表达式
		 */
		String integer() {
			if (!this.type.matches("bigint|integer|tinyint|smallint"))
				throw invalid("偏移量或下标必须是整数");
			return castSql(this.sql, "bigint");
		}

		/**
		 * 提取数组中单个元素的类型。
		 * @return 去掉最外层数组包装后的类型
		 */
		String elementType() {
			if (!this.type.startsWith("array(") || !this.type.endsWith(")"))
				throw invalid("需要数组类型");
			return this.type.substring(6, this.type.length() - 1);
		}

		/**
		 * 检查日期与其他类型之间的转换限制。
		 * @param target 已选定的目标类型
		 * @return 带有目标类型的转换表达式
		 */
		Value cast(String target) {
			if (!isText() && isDate() != (target.equals("date") || target.startsWith("timestamp")))
				throw invalid("该转换不支持日期类型");
			return new Value(castSql(this.sql, target), target);
		}

	}

}
