package io.ontoaxis.object.dto;

/**
 * 字段脱敏模板。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSecurityMaskDTO(String property, String kind, int prefix, int suffix, String symbol) {

	/**
	 * @param value 已授权按模板显示的属性原值
	 * @return 脱敏文本。长度不足时全部遮盖，避免首尾重叠泄漏原值
	 */
	public String mask(String value) {
		if (value == null || value.isEmpty())
			return value;
		return switch (kind) {
			case "NAME" -> cover(value, 1, 0);
			case "PHONE" -> cover(value, 3, 4);
			case "ID_CARD" -> cover(value, 6, 4);
			case "CARD" -> cover(value, 0, 4);
			case "EMAIL" -> {
				int at = value.lastIndexOf('@');
				yield at < 2 || at == value.length() - 1 || value.indexOf('@') != at ? symbol.repeat(6)
						: cover(value.substring(0, at), 1, 0) + value.substring(at);
			}
			case "CUSTOM" -> cover(value, prefix, suffix);
			default -> symbol.repeat(6);
		};
	}

	private String cover(String value, int left, int right) {
		int length = value.codePointCount(0, value.length());
		if (length <= left + right)
			return symbol.repeat(6);
		return value.substring(0, value.offsetByCodePoints(0, left))
				+ symbol.repeat(Math.min(32, length - left - right))
				+ value.substring(value.offsetByCodePoints(value.length(), -right));
	}
}
