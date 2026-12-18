package io.ontoaxis.object.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.enums.ObjectPropertyType;

/**
 * 映射值的无损转换。数据集列和默认值使用相同的属性约束，错误消息不包含源值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class PropertyValues {

	private static final Pattern DECIMAL = Pattern.compile("decimal\\((\\d+),\\s*(\\d+)\\)");

	private PropertyValues() {
	}

	/** 类型声明本身必须兼容，不能因为本次样例恰好没有小数或为空就放宽限制。 */
	static void checkColumn(ObjectPropertyDTO property, DatasetColumnDTO column) {
		String type = column.type().toLowerCase(Locale.ROOT);
		boolean text = type.startsWith("varchar") || type.startsWith("char") || type.equals("uuid");
		int digits = switch (type) {
			case "tinyint" -> 3;
			case "smallint" -> 5;
			case "integer" -> 10;
			case "bigint" -> 19;
			default -> 0;
		};
		boolean supported = switch (ObjectPropertyType.valueOf(property.type())) {
			case STRING -> text || digits > 0 || DECIMAL.matcher(type).matches() || type.equals("boolean")
					|| type.startsWith("timestamp") || type.equals("date") || type.equals("double")
					|| type.equals("real");
			case BOOLEAN -> type.equals("boolean");
			case INTEGER -> digits > 0;
			case DECIMAL -> fitsDecimal(property, type, digits);
			case DATE -> text || type.equals("date");
			case DATETIME -> text || type.startsWith("timestamp");
			case ENUM, REFERENCE -> text;
		};
		if (!supported)
			throw invalid(property, "来源字段类型不兼容或精度不足，请先在数据管道转换");
		if (!column.unit().isEmpty() && !column.unit().equals(property.unit()))
			throw invalid(property, "单位与来源不一致，请先换算");
	}

	private static boolean fitsDecimal(ObjectPropertyDTO property, String type, int digits) {
		int fraction = 0;
		if (digits == 0) {
			var match = DECIMAL.matcher(type);
			if (!match.matches())
				return false;
			fraction = Integer.parseInt(match.group(2));
			digits = Integer.parseInt(match.group(1)) - fraction;
		}
		return fraction <= property.scale() && digits <= property.precision() - property.scale();
	}

	/** 返回精确的规范文本，避免浮点舍入或同一主键以不同格式绕过重复检查。 */
	static String normalize(ObjectPropertyDTO property, String value) {
		if (value == null)
			return null;
		try {
			return switch (ObjectPropertyType.valueOf(property.type())) {
				case STRING, REFERENCE -> value;
				case BOOLEAN -> {
					if (!"true".equals(value) && !"false".equals(value))
						throw invalid(property, "应为 true 或 false");
					yield value;
				}
				case INTEGER -> Long.toString(Long.parseLong(value));
				case DATE -> LocalDate.parse(value).toString();
				case DATETIME -> dateTime(value);
				case ENUM -> {
					if (!property.options().contains(value))
						throw invalid(property, "不在枚举选项内");
					yield value;
				}
				case DECIMAL -> {
					if (value.length() > 128 || !value.matches("[+-]?[0-9]+(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]{1,3})?"))
						throw invalid(property, "无效小数");
					BigDecimal amount = new BigDecimal(value).setScale(property.scale(), RoundingMode.UNNECESSARY);
					if (amount.precision() > property.precision())
						throw invalid(property, "超过声明精度");
					yield amount.toPlainString();
				}
			};
		}
		catch (ArithmeticException | NumberFormatException | DateTimeException malformed) {
			throw invalid(property, "格式无效或无法保留精度");
		}
	}

	private static String dateTime(String value) {
		String iso = value.replaceFirst(" ", "T");
		int zone = iso.indexOf(' ');
		if (zone > 0) {
			var time = LocalDateTime.parse(iso.substring(0, zone));
			var offsets = ZoneId.of(iso.substring(zone + 1)).getRules().getValidOffsets(time);
			// 夏令时重叠或缺失时不得猜测瞬间。
			if (offsets.size() != 1)
				throw new DateTimeException("本地时间对应的时区偏移不唯一");
			return time.toInstant(offsets.getFirst()).toString();
		}
		try {
			return OffsetDateTime.parse(iso).toInstant().toString();
		}
		catch (DateTimeParseException local) {
			return LocalDateTime.parse(iso).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
		}
	}

	static BusinessException invalid(ObjectPropertyDTO field, String reason) {
		return new BusinessException(422, "INVALID_OBJECT_PROPERTY", "属性 " + field.code() + " · " + reason);
	}

}
