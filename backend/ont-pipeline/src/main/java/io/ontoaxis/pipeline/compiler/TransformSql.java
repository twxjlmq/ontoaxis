package io.ontoaxis.pipeline.compiler;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.ontoaxis.pipeline.dto.FlowFieldDTO;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import io.ontoaxis.pipeline.dto.FlowStepDTO;

import static io.ontoaxis.pipeline.compiler.RuleSql.choice;
import static io.ontoaxis.pipeline.compiler.RuleSql.columns;
import static io.ontoaxis.pipeline.compiler.RuleSql.invalid;
import static io.ontoaxis.pipeline.compiler.RuleSql.quote;

/**
 * 编译转换路径中一次投影所需的字段和查询。
 * <p>
 * {@link FlowCompiler} 按步骤提供当前可见列，连续的分组或透视指标合用一次聚合。 列计算交由 {@link ExpressionSql}
 * 解析，结果只对下一步及后续节点可见。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class TransformSql {

	private final List<FlowFieldDTO> fields;

	private final RuleSql rules;

	private final String nodeId;

	/**
	 * 创建一次投影的列解析上下文。
	 * @param node 所属转换节点
	 * @param fields 上一步的可见字段，保留输出顺序
	 * @param parameters 全部步骤共享的绑定值列表
	 */
	TransformSql(FlowNodeDTO node, List<FlowFieldDTO> fields, List<String> parameters) {
		this.fields = fields;
		this.rules = new RuleSql(node, fields, parameters);
		this.nodeId = node.id();
	}

	/**
	 * 判定当前步骤是否支持样例逐行对照。
	 * @param step 待预览的转换
	 * @return 输出行与输入行能一一对应时返回真
	 */
	static boolean preservesRows(FlowStepDTO step) {
		return switch (step.kind()) {
			case "DERIVE", "SELECT", "DROP", "RENAME", "WINDOW" -> true;
			default -> false;
		};
	}

	/**
	 * 按当前输入结构编译单步转换或同组指标。
	 * @param group 一个转换步骤或连续的同类聚合、透视指标
	 * @param input 编译器分配的上游公共表表达式名称
	 * @return 下游可用的列和本步查询
	 * @throws io.ontoaxis.core.exception.BusinessException 转换不支持或字段配置无效
	 */
	Query compile(List<FlowStepDTO> group, String input) {
		FlowStepDTO first = group.getFirst();
		String tail = " FROM " + input;
		return switch (first.kind()) {
			case "DERIVE" -> append(first, expression(first), tail);
			case "FILTER" ->
				new Query(this.fields, columns(this.fields), tail + " WHERE " + expression(first).condition());
			case "SELECT" -> project(this.rules.select(first.fields(), false), tail);
			case "DROP" -> {
				List<FlowFieldDTO> excluded = this.rules.select(first.fields(), false);
				yield project(this.fields.stream().filter(f -> !excluded.contains(f)).toList(), tail);
			}
			case "RENAME" -> rename(first, tail);
			case "AGGREGATE", "PIVOT" -> aggregate(group, tail);
			case "WINDOW" -> window(first, tail);
			case "UNPIVOT" -> unpivot(first, tail);
			case "EXPLODE" -> explode(first, tail);
			default -> throw invalid("未知的转换步骤");
		};
	}

	/**
	 * 用本步可见列解析表达式。
	 * @param step 带有表达式的操作
	 * @return 推导出类型的表达式
	 */
	private ExpressionSql.Value expression(FlowStepDTO step) {
		return new ExpressionSql(this.rules).compile(step.expression());
	}

	/**
	 * 保留选定的列及其原始血缘。
	 * @param selected 按输出顺序选出的列
	 * @param tail 上游来源子句
	 * @return 显式列投影
	 */
	private Query project(List<FlowFieldDTO> selected, String tail) {
		return new Query(selected, columns(selected), tail);
	}

	/**
	 * 在原有位置更新列名并记录转换来源。
	 * @param step 包含源列与目标列名的操作
	 * @param tail 上游来源子句
	 * @return 仅替换目标列名称的投影
	 */
	private Query rename(FlowStepDTO step, String tail) {
		String name = this.rules.alias(step.target());
		FlowFieldDTO original = this.rules.find(step.field());
		List<FlowFieldDTO> fields = new ArrayList<>(this.fields);
		fields.set(fields.indexOf(original),
				new FlowFieldDTO(name, original.type(), original.origin() + " → " + this.nodeId));
		List<String> projection = this.fields.stream()
			.map(f -> quote(f.name()) + (f == original ? " AS " + quote(name) : ""))
			.toList();
		return new Query(fields, String.join(", ", projection), tail);
	}

	/**
	 * 在已有投影末尾增加一列。
	 * @param step 指定输出列名的操作
	 * @param value 新列的计算表达式与类型
	 * @param tail 来源子句及本步所需的展开操作
	 * @return 带新增列的查询
	 */
	private Query append(FlowStepDTO step, ExpressionSql.Value value, String tail) {
		String name = this.rules.alias(step.target());
		List<FlowFieldDTO> fields = new ArrayList<>(this.fields);
		fields.add(new FlowFieldDTO(name, value.type(), this.nodeId));
		return new Query(fields, columns(this.fields) + ", " + value.sql() + " AS " + quote(name), tail);
	}

	/**
	 * 在同一次分组中计算多个指标，透视值按输出顺序绑定。
	 * @param group 连续的同类指标，第一项决定分组列及透视列
	 * @param tail 上游来源子句
	 * @return 分组键和固定指标列构成的查询
	 */
	private Query aggregate(List<FlowStepDTO> group, String tail) {
		FlowStepDTO first = group.getFirst();
		boolean pivot = "PIVOT".equals(first.kind());
		List<FlowFieldDTO> fields = new ArrayList<>(this.rules.select(first.fields(), true));
		String keys = columns(fields);
		List<String> columns = new ArrayList<>();
		if (!keys.isEmpty())
			columns.add(keys);
		for (FlowStepDTO step : group) {
			if (step.fields() != null && !step.fields().isEmpty() && !step.fields().equals(first.fields()))
				throw invalid("同一组的指标须使用相同分组键");
			String name = this.rules.alias(step.target());
			String op = choice(step.operator(), "MIN", "MAX", "COUNT", "COUNT_DISTINCT", "SUM", "AVG");
			String filter = "";
			FlowFieldDTO value;
			if (pivot) {
				if (first.field() == null || step.field() != null && !first.field().equals(step.field()))
					throw invalid("透视列必须一致");
				FlowFieldDTO key = this.rules.find(first.field());
				if (!key.type().toLowerCase(Locale.ROOT).matches("varchar(?:\\(\\d+\\))?"))
					throw invalid("透视列须为文本");
				filter = " FILTER (WHERE " + quote(key.name()) + " = " + this.rules.bind(name) + ")";
				value = columnArgument(step);
			}
			else
				value = this.rules.find(step.field());
			ExpressionSql.Value metric = metric(op, value);
			fields.add(new FlowFieldDTO(name, metric.type(), value.origin() + " → " + this.nodeId));
			columns.add(metric.sql() + filter + " AS " + quote(name));
		}
		return new Query(fields, String.join(", ", columns), tail + (keys.isEmpty() ? "" : " GROUP BY " + keys));
	}

	/**
	 * 独立聚合节点与转换面板共用聚合类型规则。
	 * @param op 已校验的聚合运算
	 * @param field 被聚合的字段
	 * @return 聚合表达式与推导后的数值或原列类型
	 */
	static ExpressionSql.Value metric(String op, FlowFieldDTO field) {
		String type = field.type();
		String arg = quote(field.name());
		if (op.equals("COUNT_DISTINCT"))
			return new ExpressionSql.Value("COUNT(DISTINCT " + arg + ")", "bigint");
		if (op.equals("COUNT"))
			type = "bigint";
		if (op.equals("AVG") || op.equals("SUM")) {
			RuleSql.numeric(field);
			if (type.startsWith("decimal(")) {
				if (op.equals("SUM"))
					type = type.replaceFirst("decimal\\(\\d+,", "decimal(38,");
			}
			else if (!type.equals("real") && !type.equals("double")) {
				type = op.equals("AVG") ? "double" : "bigint";
				arg = "CAST(" + arg + " AS " + type + ")";
			}
		}
		return new ExpressionSql.Value(op + "(" + arg + ")", type);
	}

	/**
	 * 限制指标引用为单一列，防止将复合表达式当作字段名。
	 * @param step 窗口或透视操作
	 * @return 当前输入中的指标字段
	 */
	private FlowFieldDTO columnArgument(FlowStepDTO step) {
		if (step.expression() == null || !"COLUMN".equals(step.expression().op())
				|| step.expression().args() != null && !step.expression().args().isEmpty())
			throw invalid("请选择指标列");
		return this.rules.find(step.expression().value());
	}

	/**
	 * 按分区和升序键追加窗口列，累计求和使用逐行窗口。
	 * @param step 窗口函数、分区、排序与可选指标列
	 * @param tail 上游来源子句
	 * @return 保留输入行的窗口查询
	 */
	private Query window(FlowStepDTO step, String tail) {
		String keys = columns(this.rules.select(step.fields(), true));
		String order = quote(this.rules.find(step.field()).name());
		String op = choice(step.operator(), "ROW_NUMBER", "DENSE_RANK", "RANK", "LAG", "LEAD", "SUM");
		String type = "bigint";
		String sql = op + "()";
		String frame = "";
		if ("SUM".equals(op)) {
			ExpressionSql.Value sum = metric(op, columnArgument(step));
			type = sum.type();
			sql = sum.sql();
			frame = " ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW";
		}
		else if ("LAG".equals(op) || "LEAD".equals(op)) {
			FlowFieldDTO value = columnArgument(step);
			type = value.type();
			sql = op + "(" + quote(value.name()) + ")";
		}
		sql += " OVER (" + (keys.isEmpty() ? "" : "PARTITION BY " + keys + " ") + "ORDER BY " + order
				+ " ASC NULLS LAST" + frame + ")";
		return append(step, new ExpressionSql.Value(sql, type), tail);
	}

	/**
	 * 按相同位置展开列名数组和对应值数组，保留未参与转换的字段。
	 * @param step 同类型的待转换列及新的名称列和值列
	 * @param tail 上游来源子句
	 * @return 每个待转换列对应一行的查询
	 */
	private Query unpivot(FlowStepDTO step, String tail) {
		List<FlowFieldDTO> selected = this.rules.select(step.fields(), false);
		String type = selected.getFirst().type();
		if (selected.stream().anyMatch(f -> !f.type().equalsIgnoreCase(type)))
			throw invalid("逆透视需要相同类型的列");
		String label = this.rules.alias(step.field());
		String value = this.rules.alias(step.target());
		List<FlowFieldDTO> fields = new ArrayList<>(this.fields.stream().filter(f -> !selected.contains(f)).toList());
		String keys = columns(fields);
		List<String> names = selected.stream().map(f -> "CAST(" + this.rules.bind(f.name()) + " AS varchar)").toList();
		String projection = (keys.isEmpty() ? "" : keys + ", ") + "__oa_name AS " + quote(label) + ", __oa_value AS "
				+ quote(value);
		fields.add(new FlowFieldDTO(label, "varchar", this.nodeId));
		fields.add(new FlowFieldDTO(value, type, this.nodeId));
		return new Query(fields, projection, tail + " CROSS JOIN UNNEST(ARRAY[" + String.join(", ", names) + "], ARRAY["
				+ columns(selected) + "]) AS u(__oa_name, __oa_value)");
	}

	/**
	 * 将数组展开为多行，保留原有列并追加单个元素。
	 * @param step 数组列与目标列名
	 * @param tail 上游来源子句
	 * @return 按数组元素展开的查询
	 */
	private Query explode(FlowStepDTO step, String tail) {
		FlowFieldDTO field = this.rules.find(step.field());
		String type = new ExpressionSql.Value("", field.type().toLowerCase(Locale.ROOT)).elementType();
		if (type.startsWith("row("))
			throw invalid("请先选择标量元素的数组");
		return append(step, new ExpressionSql.Value("__oa_value", type),
				tail + " CROSS JOIN UNNEST(" + quote(field.name()) + ") AS u(__oa_value)");
	}

	/**
	 * 描述一次转换的可见列与查询片段。
	 *
	 * @param fields 下游可引用的列，不含预览内部字段
	 * @param projection 按字段顺序生成的显式投影
	 * @param tail 来源、过滤或分组子句
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	record Query(List<FlowFieldDTO> fields, String projection, String tail) {
	}

}
