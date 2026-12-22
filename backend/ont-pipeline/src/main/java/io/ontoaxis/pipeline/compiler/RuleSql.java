package io.ontoaxis.pipeline.compiler;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.pipeline.dto.FlowFieldDTO;
import io.ontoaxis.pipeline.dto.FlowMappingDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;

/**
 * 单节点的字段投影和表达式。类型、列、函数必须分别通过校验，常量只写入绑定列表。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class RuleSql {

	private final FlowNodeDTO node;

	private final List<FlowFieldDTO> fields;

	private final List<String> parameters;

	/**
	 * 建立对当前输入列和查询绑定参数的访问。
	 * @param node 当前规则，仅进行字段校验或等值筛选时可为空
	 * @param fields 当前步骤可见列
	 * @param parameters 按占位符顺序追加的参数
	 */
	RuleSql(FlowNodeDTO node, List<FlowFieldDTO> fields, List<String> parameters) {
		this.node = node;
		this.fields = fields;
		this.parameters = parameters;
	}

	/**
	 * 按 Trino 标识符语法转义双引号。
	 * @param name 已确认的标识符
	 * @return 带定界符的名称
	 */
	static String quote(String name) {
		return "\"" + name.replace("\"", "\"\"") + "\"";
	}

	/**
	 * 为数据集查询生成参数化等值条件。
	 * @param fields 可筛选列
	 * @param parameters 查询的现有参数，本方法会追加筛选值
	 * @param field 目标字段
	 * @param value 待比较的常量文本
	 * @return 与列类型一致的比较条件
	 */
	static String equality(List<FlowFieldDTO> fields, List<String> parameters, String field, String value) {
		RuleSql selection = new RuleSql(null, fields, parameters);
		return selection.filter("EQ", selection.find(field), value);
	}

	/**
	 * 保持字段选择顺序，逐一引用可见列。
	 * @param fields 待投影字段，允许空列表
	 * @return 逗号分隔的列名，空列表对应空串
	 */
	static String columns(List<FlowFieldDTO> fields) {
		return fields.stream().map(f -> quote(f.name())).collect(Collectors.joining(", "));
	}

	/**
	 * 只接受当前操作支持的取值。
	 * @param value 待检查值
	 * @param options 编译器定义的候选值
	 * @return 已通过检查的值
	 */
	static String choice(String value, String... options) {
		if (value == null || !List.of(options).contains(value))
			throw invalid("请选择支持的操作符或类型");
		return value;
	}

	/**
	 * 构造统一的管道校验异常。
	 * @param message 可向操作者显示的原因
	 * @return 包含校验错误码的业务异常
	 */
	static BusinessException invalid(String message) {
		return new BusinessException(422, "INVALID_FLOW", message);
	}

	/**
	 * 检查输出列名的长度和字符范围。
	 * @param target 用户填写的列名或前缀
	 * @return 通过检查的名称
	 */
	String alias(String target) {
		if (target == null || !target.matches("[\\p{L}_][\\p{L}\\p{N}_]{0,127}"))
			throw invalid("输出名须以字母或下划线开头，仅可包含文字、数字或下划线");
		return target;
	}

	/**
	 * 按精确名称查找当前输入列。
	 * @param name 要引用的字段
	 * @return 对应的可见列
	 */
	FlowFieldDTO find(String name) {
		return this.fields.stream()
			.filter(f -> f.name().equals(name))
			.findFirst()
			.or(() -> legacy(name))
			.orElseThrow(() -> invalid("字段不存在，请检查上游选择或结构变化"));
	}

	/**
	 * 兼容旧版默认右表前缀清空后仍保存的下游引用，仅在精确字段缺失时回退。
	 * @param name 请求的字段名
	 * @return 移除旧默认前缀后可匹配的字段
	 */
	private Optional<FlowFieldDTO> legacy(String name) {
		if (name == null || !name.startsWith("r_") || name.length() == 2)
			return Optional.empty();
		String fallback = name.substring(2);
		return this.fields.stream().filter(f -> f.name().equals(fallback)).findFirst();
	}

	/**
	 * 依照选择顺序解析列并拒绝重复项。
	 * @param names 选择的字段名，缺失时按空列表处理
	 * @param emptyAllowed 是否允许不选择列
	 * @return 保持选择顺序的字段列表
	 */
	List<FlowFieldDTO> select(List<String> names, boolean emptyAllowed) {
		if (names == null || names.isEmpty()) {
			if (!emptyAllowed)
				throw invalid("请至少选择一个字段");
			return List.of();
		}
		if (new HashSet<>(names).size() != names.size())
			throw invalid("字段不能重复");
		return names.stream().map(this::find).toList();
	}

	/**
	 * 检查常量长度并追加到参数列表。
	 * @param value 非空引用的常量文本，允许空字符串
	 * @return 与该参数对应的占位符
	 */
	String bind(String value) {
		if (value == null || value.length() > 256 || value.indexOf(0) >= 0)
			throw invalid("常量缺失或长度超过限制");
		this.parameters.add(value);
		return "?";
	}

	/**
	 * 识别允许参与标量操作的 Trino 类型，统一可变长文本的宽度口径。
	 * @param type 来自已解析列的类型名
	 * @return 标准化的类型名
	 */
	private static String scalar(String type) {
		String simple = type.toUpperCase(Locale.ROOT);
		if (simple.matches("VARCHAR(?:\\(\\d+\\))?"))
			return "VARCHAR";
		if (simple.matches("TIMESTAMP(?:\\(\\d+\\))?|DECIMAL\\(\\d+, ?\\d+\\)"))
			return simple;
		return choice(simple, "BIGINT", "INTEGER", "TINYINT", "SMALLINT", "REAL", "DOUBLE", "BOOLEAN", "DATE");
	}

	/**
	 * 按目标列类型验证常量再绑定，防止比较前发生隐式截断。
	 * @param field 确定目标类型的字段
	 * @param value 常量的文本表示
	 * @return 带必要类型转换的占位符
	 */
	String typedValue(FlowFieldDTO field, String value) {
		String type = scalar(field.type());
		if (value == null)
			throw invalid("请填写匹配值");
		try {
			switch (type) {
				case "VARCHAR" -> {
					return bind(value);
				}
				case "DATE" -> LocalDate.parse(value);
				case "BOOLEAN" -> choice(value.toLowerCase(Locale.ROOT), "true", "false");
				case "BIGINT" -> Long.parseLong(value);
				case "INTEGER" -> Integer.parseInt(value);
				case "SMALLINT" -> Short.parseShort(value);
				case "TINYINT" -> Byte.parseByte(value);
				default -> {
					if (type.startsWith("TIMESTAMP")) {
						LocalDateTime.parse(value.replace(' ', 'T'));
						value = value.replace('T', ' ');
					}
					else if (type.startsWith("DECIMAL"))
						validateDecimal(type, value);
					else if (!value.matches("[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?")
							|| !Double.isFinite(Double.parseDouble(value))
							|| ("REAL".equals(type) && !Float.isFinite(Float.parseFloat(value))))
						throw invalid("请输入有限的浮点数");
				}
			}
		}
		catch (IllegalArgumentException | java.time.DateTimeException ex) {
			throw invalid("参数与字段类型不匹配");
		}
		return "CAST(" + bind(value) + " AS " + type + ")";
	}

	/**
	 * 检查定点常量在指定精度和小数位数下能否无损表示。
	 * @param type 已验证格式的定点类型
	 * @param value 十进制常量
	 */
	private static void validateDecimal(String type, String value) {
		if (!value.matches("[+-]?\\d+(?:\\.\\d+)?"))
			throw invalid("请输入有效的十进制数");
		int comma = type.indexOf(',');
		int precision = Integer.parseInt(type.substring("DECIMAL(".length(), comma));
		int scale = Integer.parseInt(type.substring(comma + 1, type.length() - 1).strip());
		BigDecimal decimal = new BigDecimal(value).stripTrailingZeros();
		if (decimal.signum() != 0
				&& (decimal.scale() > scale || decimal.precision() - decimal.scale() > precision - scale))
			throw invalid("常量超出字段允许的十进制精度");
	}

	/**
	 * 编译单列过滤条件，包含操作仅接受文本列。
	 * @param operator 过滤运算
	 * @param field 被筛选的列
	 * @param value 比较值，判断空值时可省略
	 * @return 过滤条件片段
	 */
	String filter(String operator, FlowFieldDTO field, String value) {
		String col = quote(field.name());
		String op = switch (choice(operator, "EQ", "NE", "GT", "GE", "LT", "LE", "IS_NULL", "NOT_NULL", "CONTAINS")) {
			case "EQ" -> "=";
			case "NE" -> "<>";
			case "GT" -> ">";
			case "GE" -> ">=";
			case "LT" -> "<";
			case "LE" -> "<=";
			case "IS_NULL" -> "IS NULL";
			case "NOT_NULL" -> "IS NOT NULL";
			default -> "CONTAINS";
		};
		if (op.startsWith("IS "))
			return col + " " + op;
		if (op.equals("CONTAINS")) {
			if (!scalar(field.type()).equals("VARCHAR"))
				throw invalid("包含条件仅适用于文本");
			return "strpos(" + col + ", " + bind(value) + ") > 0";
		}
		return col + " " + op + " " + typedValue(field, value);
	}

	/**
	 * 按配置顺序绑定映射值，未命中时保留原值。
	 * @param field 待转换的文本列
	 * @return 状态转换表达式
	 */
	private String mapping(FlowFieldDTO field) {
		if (!scalar(field.type()).equals("VARCHAR"))
			throw invalid("状态映射仅支持文本，请先转换类型");
		if (this.node.mapping() == null || this.node.mapping().isEmpty())
			throw invalid("请填写状态映射");
		String col = quote(field.name());
		StringBuilder expression = new StringBuilder("CASE ").append(col);
		Set<String> seen = new HashSet<>();
		for (FlowMappingDTO pair : this.node.mapping()) {
			if (!seen.add(pair.from()))
				throw invalid("状态编码不能重复");
			expression.append(" WHEN ").append(bind(pair.from())).append(" THEN ").append(bind(pair.to()));
		}
		return expression.append(" ELSE ").append(col).append(" END").toString();
	}

	/**
	 * 校验当前列适用于数值运算。
	 * @param field 待计算的字段
	 */
	static void numeric(FlowFieldDTO field) {
		if (!field.type()
			.toLowerCase(Locale.ROOT)
			.matches("tinyint|smallint|integer|bigint|double|real|decimal\\(\\d+, ?\\d+\\)"))
			throw invalid("该规则需要数值字段");
	}

	/**
	 * 构造双精度四则运算，右值取自列或常量。
	 * @param field 左操作数
	 * @return 带除零保护的数值计算片段
	 */
	private String arithmetic(FlowFieldDTO field) {
		numeric(field);
		String op = choice(this.node.operator(), "ADD", "SUBTRACT", "MULTIPLY", "DIVIDE");
		String operand;
		if (this.node.other() != null && !this.node.other().isBlank()) {
			if (this.node.value() != null && !this.node.value().isBlank())
				throw invalid("常量和计算字段只能指定一个");
			numeric(find(this.node.other()));
			operand = quote(this.node.other());
		}
		else {
			String value = this.node.value();
			if (value == null || !value.matches("-?\\d{1,18}(?:\\.\\d{1,12})?"))
				throw invalid("请输入有效的数值常量");
			if (op.equals("DIVIDE") && new BigDecimal(value).signum() == 0)
				throw invalid("除数不能为零");
			operand = bind(value);
		}
		String symbol = switch (op) {
			case "ADD" -> "+";
			case "SUBTRACT" -> "-";
			case "MULTIPLY" -> "*";
			default -> "/";
		};
		String right = "CAST(" + operand + " AS DOUBLE)";
		if ("DIVIDE".equals(op))
			right = "NULLIF(" + right + ", 0)";
		return "CAST(" + quote(field.name()) + " AS DOUBLE) " + symbol + " " + right;
	}

	/**
	 * 依据原列和换算系数的小数位数推导结果精度。
	 * @param field 待换算的数值列
	 * @return 双精度或精确到目标小数位的定点类型
	 */
	private String conversionType(FlowFieldDTO field) {
		numeric(field);
		String factor = this.node.value();
		if (factor == null || !factor.matches("-?\\d{1,18}(?:\\.\\d{1,12})?") || new BigDecimal(factor).signum() == 0)
			throw invalid("请输入非零换算系数");
		String source = scalar(field.type());
		if ("DOUBLE".equals(source) || "REAL".equals(source))
			return "double";
		int scale = new BigDecimal(factor).scale();
		if (source.startsWith("DECIMAL"))
			scale += Integer.parseInt(source.substring(source.indexOf(',') + 1, source.length() - 1).strip());
		if (scale > 38)
			throw invalid("换算后小数位超过 38 位");
		return "decimal(38," + scale + ")";
	}

	/**
	 * 按输出节点的映射顺序选择字段，保留来源和类型。沿用原名时允许元数据中已有的特殊字符。
	 * @param output 接收输出数据集的可见列
	 * @return 仅包含已解析列和合法别名的投影
	 */
	String projectOutput(List<FlowFieldDTO> output) {
		List<String> projection = new ArrayList<>();
		for (FlowMappingDTO pair : this.node.mapping()) {
			FlowFieldDTO field = find(pair.from());
			String column = quote(field.name());
			if (!field.name().equals(pair.to())) {
				String name = alias(pair.to());
				column += " AS " + quote(name);
				field = new FlowFieldDTO(name, field.type(), field.origin());
			}
			output.add(field);
			projection.add(column);
		}
		return String.join(", ", projection);
	}

	/**
	 * 根据单列规则生成投影，并按相同顺序追加结果列。
	 * @param output 接收保留、替换或新增列的列表
	 * @return 显式列及计算表达式组成的投影
	 */
	String project(List<FlowFieldDTO> output) {
		FlowFieldDTO field = find(this.node.field());
		String type = field.type();
		String name = field.name();
		String col = quote(name);
		String expr;
		boolean append = false;
		switch (this.node.kind()) {
			case "RENAME" -> {
				name = alias(this.node.target());
				expr = col;
			}
			case "CAST", "DATE" -> {
				type = "DATE".equals(this.node.kind()) ? "DATE"
						: choice(this.node.operator(), "VARCHAR", "BIGINT", "DOUBLE", "BOOLEAN", "DATE", "TIMESTAMP");
				String source = scalar(field.type());
				if (!source.equals("VARCHAR") && !type.equals("VARCHAR") && !source.startsWith(type)) {
					if (type.equals("DATE") || type.equals("TIMESTAMP")) {
						if (!source.startsWith("TIMESTAMP") && !source.equals("DATE"))
							throw invalid("日期转换需要文本或日期时间字段");
					}
					else if (source.startsWith("TIMESTAMP") || source.equals("DATE"))
						throw invalid("不支持该日期转换");
				}
				if ("TIMESTAMP".equals(type))
					type = "TIMESTAMP(3)";
				expr = "CAST(" + col + " AS " + type + ")";
				type = type.toLowerCase(Locale.ROOT);
			}
			case "FILL" -> {
				expr = "coalesce(" + col + ", " + typedValue(field, this.node.value()) + ")";
				if ("VARCHAR".equals(scalar(type))) {
					type = "varchar";
					expr = "CAST(" + expr + " AS VARCHAR)";
				}
			}
			case "MAP" -> {
				expr = "CAST(" + mapping(field) + " AS VARCHAR)";
				type = "varchar";
			}
			case "UNIT" -> {
				name = alias(this.node.target());
				type = conversionType(field);
				String factorType = "double".equals(type) ? type
						: "decimal(30," + new BigDecimal(this.node.value()).scale() + ")";
				expr = "CAST(" + col + " * CAST(" + bind(this.node.value()) + " AS " + factorType + ") AS " + type
						+ ")";
				append = true;
			}
			case "CALCULATE" -> {
				name = alias(this.node.target());
				expr = arithmetic(field);
				type = "double";
				append = true;
			}
			default -> throw invalid("不支持该规则类型");
		}
		List<String> projection = new ArrayList<>();
		FlowFieldDTO result = new FlowFieldDTO(name, type, field.origin() + " → " + this.node.id());
		for (FlowFieldDTO current : this.fields) {
			if (!append && current == field) {
				output.add(result);
				projection.add(expr + " AS " + quote(name));
			}
			else {
				output.add(current);
				projection.add(quote(current.name()));
			}
		}
		if (append) {
			output.add(result);
			projection.add(expr + " AS " + quote(name));
		}
		return String.join(", ", projection);
	}

}
