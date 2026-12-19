package io.ontoaxis.logic.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.logic.enums.LogicValueType;
import io.ontoaxis.object.dto.ObjectBucketDTO;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.json.JsonMapper;

/**
 * 以规范文本表示受限值。集合只接收一维 JSON 数组，按元素解析以尽早拒绝非法结构。 数值和数值数组比较均使用相同的十进制规范化，不经浮点数转换。
 *
 * @param type 函数语义类型
 * @param text 对外的规范文本
 * @param items 集合的规范元素，标量为空列表
 * @author 乌草坡
 * @since 0.1.0
 */
record LogicValue(LogicValueType type, String text, List<String> items) {

	private static final JsonMapper JSON = new JsonMapper();

	private static final Pattern DECIMAL = Pattern.compile("-?[0-9]{1,38}(?:\\.[0-9]{1,18})?");

	private static final Pattern DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

	/**
	 * @param type 已解析的声明类型
	 * @param raw 原始输入文本
	 * @param budget 当前求值预算
	 * @return 类型校验通过的值
	 */
	static LogicValue parse(LogicValueType type, String raw, LogicBudget budget) {
		if (raw == null) {
			throw invalid("请提供函数值");
		}
		budget.consume(raw.length());
		if (raw.indexOf(0) >= 0) {
			throw invalid("函数值不能包含空字符");
		}
		return switch (type) {
			case STRING -> string(raw);
			case BOOLEAN -> {
				if (!"true".equals(raw) && !"false".equals(raw)) {
					throw invalid("布尔值必须为 true 或 false");
				}
				yield bool(Boolean.parseBoolean(raw));
			}
			case NUMBER -> new LogicValue(type, decimal(raw), List.of());
			case DATE -> {
				if (!DATE.matcher(raw).matches() || raw.startsWith("0000")) {
					throw invalid("日期格式应为 yyyy-MM-dd");
				}
				try {
					yield date(LocalDate.parse(raw));
				}
				catch (DateTimeParseException ex) {
					throw new BusinessException(422, "LOGIC_INVALID", "请输入有效日期", ex);
				}
			}
			case NUMBER_LIST, STRING_LIST -> parseList(type, raw, budget);
			case AGGREGATION_2D, AGGREGATION_3D -> throw invalid("聚合结果只能由计算步骤生成");
		};
	}

	/**
	 * @param type 文本或数值集合类型
	 * @param raw 一维 JSON 数组
	 * @param budget 当前调用的资源预算
	 * @return 按声明类型规范化的集合
	 */
	private static LogicValue parseList(LogicValueType type, String raw, LogicBudget budget) {
		List<String> values = new ArrayList<>();
		try (JsonParser parser = JSON.createParser(raw)) {
			if (parser.nextToken() != JsonToken.START_ARRAY) {
				throw invalid("集合必须为 JSON 数组");
			}
			while (parser.nextToken() != JsonToken.END_ARRAY) {
				budget.checkItems(values.size() + 1);
				JsonToken token = parser.currentToken();
				if (token != JsonToken.VALUE_STRING && !(type == LogicValueType.NUMBER_LIST
						&& (token == JsonToken.VALUE_NUMBER_INT || token == JsonToken.VALUE_NUMBER_FLOAT))) {
					throw invalid("集合元素类型与声明不符");
				}
				String item = parser.getString();
				if (item.indexOf(0) >= 0) {
					throw invalid("集合元素不能包含空字符");
				}
				values.add(type == LogicValueType.NUMBER_LIST ? decimal(item) : item);
			}
			if (parser.nextToken() != null) {
				throw invalid("集合后不能有其他内容");
			}
			return collection(type, values);
		}
		catch (JacksonException ex) {
			throw new BusinessException(422, "LOGIC_INVALID", "集合必须为有效的 JSON 数组", ex);
		}
	}

	/**
	 * @param raw 普通十进制文本，不接受指数
	 * @return 去除多余零后的数值文本
	 */
	private static String decimal(String raw) {
		// 严格限制原始位数并禁用指数，防止短输入在展开为普通十进制时耗尽内存。
		if (!DECIMAL.matcher(raw).matches()) {
			throw invalid("请输入十进制数，最多 38 位有效数字和 18 位小数");
		}
		BigDecimal value = new BigDecimal(raw);
		if (value.precision() > 38) {
			throw invalid("数值精度超过 38 位");
		}
		return value.stripTrailingZeros().toPlainString();
	}

	/**
	 * @return 可用于精确算术的标量值
	 */
	BigDecimal number() {
		return new BigDecimal(this.text);
	}

	/**
	 * @return 日期标量
	 */
	LocalDate date() {
		return LocalDate.parse(this.text);
	}

	/**
	 * @return 布尔标量
	 */
	boolean bool() {
		return Boolean.parseBoolean(this.text);
	}

	/**
	 * @param value 精确的算术结果
	 * @return 保留规范化后的数值结果，拒绝静默舍弃整数或小数精度
	 */
	static LogicValue number(BigDecimal value) {
		BigDecimal compact = value.stripTrailingZeros();
		if (compact.precision() - Math.min(0, compact.scale()) > 38 || compact.scale() > 18) {
			throw new BusinessException(422, "LOGIC_CALCULATION", "计算结果超出十进制精度");
		}
		return new LogicValue(LogicValueType.NUMBER, compact.toPlainString(), List.of());
	}

	/**
	 * @param date 计算日期
	 * @return 日期结果
	 */
	static LogicValue date(LocalDate date) {
		if (date.getYear() < 1 || date.getYear() > 9999) {
			throw new BusinessException(422, "LOGIC_CALCULATION", "日期超出允许范围");
		}
		return new LogicValue(LogicValueType.DATE, date.toString(), List.of());
	}

	/**
	 * @param value 字符串内容
	 * @return 文本结果
	 */
	static LogicValue string(String value) {
		return new LogicValue(LogicValueType.STRING, value, List.of());
	}

	/**
	 * @param value 布尔值
	 * @return 逻辑结果
	 */
	static LogicValue bool(boolean value) {
		return new LogicValue(LogicValueType.BOOLEAN, Boolean.toString(value), List.of());
	}

	/**
	 * @param type 集合类型
	 * @param values 解析或筛选得到的规范元素
	 * @return 仅由规范元素组成的集合
	 */
	static LogicValue collection(LogicValueType type, List<String> values) {
		String text = type == LogicValueType.NUMBER_LIST ? "[" + String.join(",", values) + "]"
				: JSON.writeValueAsString(values);
		return new LogicValue(type, text, List.copyOf(values));
	}

	/**
	 * 空度量表示该组没有有效数值，不用零替代。
	 * @param buckets 对象服务返回的授权分组
	 * @param type 由分组维度确定的聚合类型
	 * @param budget 单次执行预算
	 * @return 与列表聚合相同的分组格式
	 */
	static LogicValue fromObjects(List<ObjectBucketDTO> buckets, LogicValueType type, LogicBudget budget) {
		budget.checkItems(buckets.size());
		List<Bucket> result = new ArrayList<>(buckets.size());
		for (ObjectBucketDTO bucket : buckets) {
			if (!bucket.value().isEmpty())
				result.add(new Bucket(bucket.keys(), bucket.value()));
		}
		return new LogicValue(type, JSON.writeValueAsString(result), List.of());
	}

	/**
	 * @param columns 按横轴、可选分段、数值排列的同长列
	 * @param budget 单次执行预算
	 * @return 按输入顺序排列的聚合结果，保留数值的十进制表示
	 */
	static LogicValue aggregation(List<LogicValue> columns, LogicBudget budget) {
		List<String> values = columns.getLast().items();
		boolean segmented = columns.size() == 3;
		if (columns.stream().anyMatch(column -> column.items().size() != values.size())) {
			throw invalid("横轴、分段和数值列表长度必须一致");
		}
		Set<List<String>> seen = new HashSet<>();
		List<Bucket> result = new ArrayList<>(values.size());
		for (int i = 0; i < values.size(); i++) {
			budget.checkItems(i + 1);
			String x = columns.getFirst().items().get(i);
			List<String> keys = segmented ? List.of(x, columns.get(1).items().get(i)) : List.of(x);
			if (!seen.add(keys)) {
				throw invalid(segmented ? "横轴和分段的组合不能重复" : "横轴值不能重复");
			}
			result.add(new Bucket(keys, values.get(i)));
		}
		LogicValueType type = segmented ? LogicValueType.AGGREGATION_3D : LogicValueType.AGGREGATION_2D;
		return new LogicValue(type, JSON.writeValueAsString(result), List.of());
	}

	/**
	 * @param message 不含用户数据的提示
	 * @return 类型校验错误
	 */
	private static BusinessException invalid(String message) {
		return new BusinessException(422, "LOGIC_INVALID", message);
	}

	/**
	 * 聚合结果的一行。
	 *
	 * @param keys 横轴键和可选分段键
	 * @param value 十进制数值
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record Bucket(List<String> keys, String value) {
	}

}
