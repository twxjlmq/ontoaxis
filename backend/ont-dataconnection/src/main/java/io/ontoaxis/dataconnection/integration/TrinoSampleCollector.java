package io.ontoaxis.dataconnection.integration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import io.ontoaxis.dataconnection.dto.SourceMetadataDTO;
import io.ontoaxis.dataconnection.dto.SourceSampleDTO;
import tools.jackson.databind.JsonNode;

/**
 * 在一次限量预览内跨页统计空值和候选键，不增加源端查询或保留未截断的长值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class TrinoSampleCollector {

	private static final int MAX_LENGTH = 256;

	private final List<List<String>> rows = new ArrayList<>();

	private List<Column> columns = List.of();

	/**
	 * 即使源表没有行，也为每列返回零空值。
	 * @param fields 受控查询中实际选择的字段
	 */
	void select(List<SourceMetadataDTO> fields) {
		this.columns = fields.stream().map(Column::new).toList();
	}

	/**
	 * @return 实际选择的字段数量
	 */
	int width() {
		return this.columns.size();
	}

	/**
	 * @return 当前跨页累计行数
	 */
	int size() {
		return this.rows.size();
	}

	/**
	 * @param values 已通过列数和总行数校验的单行数据
	 */
	void append(JsonNode values) {
		List<String> row = new ArrayList<>(width());
		for (int i = 0; i < width(); i++) {
			row.add(this.columns.get(i).observe(values.get(i)));
		}
		this.rows.add(List.copyOf(row));
	}

	/**
	 * @return 样例与列提示。空表和单行样例无法提供唯一性依据
	 */
	SourceSampleDTO result() {
		List<String> candidates = size() < 2 ? List.of()
				: this.columns.stream().filter(column -> column.candidate).map(column -> column.name).toList();
		return new SourceSampleDTO(this.columns.stream().map(column -> column.name).toList(), List.copyOf(this.rows),
				this.columns.stream().map(column -> column.nullCount).toList(), candidates);
	}

	/**
	 * 单列统计，保守地只为整数、字符和 UUID 字段提供键提示。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private static final class Column {

		private final String name;

		private final Set<String> seen = new HashSet<>();

		private int nullCount;

		private boolean candidate;

		/**
		 * @param field Trino 返回的字段及其类型
		 */
		Column(SourceMetadataDTO field) {
			this.name = field.name();
			String type = field.type().toLowerCase(Locale.ROOT);
			this.candidate = switch (type) {
				case "bigint", "integer", "smallint", "tinyint", "uuid", "varchar", "char" -> true;
				default -> type.matches("(?:var)?char\\([0-9]+\\)");
			};
		}

		/**
		 * 在替换空值和截断前排除不可靠的键候选，文本 NULL 仍是普通字符串。
		 * @param value 原始单元格
		 * @return 有长度限制的展示值
		 */
		String observe(JsonNode value) {
			if (value.isNull()) {
				this.nullCount++;
				this.candidate = false;
				return "NULL";
			}
			String text = value.isString() ? value.asString() : value.toString();
			if (text.length() > MAX_LENGTH) {
				this.candidate = false;
				int end = Character.isHighSurrogate(text.charAt(MAX_LENGTH - 1)) ? MAX_LENGTH - 1 : MAX_LENGTH;
				return text.substring(0, end) + "…";
			}
			this.candidate = this.candidate && (value.isString() || value.isIntegralNumber()) && !text.isBlank()
					&& this.seen.add(text);
			return text;
		}

	}

}
