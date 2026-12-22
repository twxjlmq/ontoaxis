package io.ontoaxis.object.service.impl;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.enums.ObjectPropertyType;
import tools.jackson.databind.json.JsonMapper;

/**
 * 从已校验的元模型生成封闭的 JSON Schema 子集，不接收客户端提供的任意表达式或外部引用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ObjectSchema {

	private static final JsonMapper JSON = new JsonMapper();

	private ObjectSchema() {
	}

	/** 显示和索引声明仅供受控渲染与后续查询规划。 */
	static String render(ObjectTypeDefinitionDTO definition) {
		var properties = new LinkedHashMap<String, Object>();
		for (var property : definition.properties())
			properties.put(property.code(), attribute(property));
		List<String> required = definition.properties()
			.stream()
			.filter(ObjectPropertyDTO::required)
			.map(ObjectPropertyDTO::code)
			.toList();
		String title = definition.pluralName().isBlank() ? definition.name() : definition.pluralName();
		Map<String, Object> schema = Map.of("$schema", "https://json-schema.org/draft/2020-12/schema", "type", "object",
				"title", title, "description", definition.description(), "additionalProperties", false, "properties",
				properties, "required", required);
		return JSON.writeValueAsString(schema);
	}

	private static Map<String, Object> attribute(ObjectPropertyDTO p) {
		var schema = new LinkedHashMap<String, Object>();
		var kind = ObjectPropertyType.valueOf(p.type());
		schema.put("type", switch (kind) {
			case INTEGER -> "integer";
			case DECIMAL -> "number";
			case BOOLEAN -> "boolean";
			default -> "string";
		});
		schema.put("title", p.name());
		schema.put("description", p.description());
		schema.put("x-type", p.type());
		schema.put("x-unit", p.unit());
		schema.put("x-display", p.display());
		schema.put("x-indexed", p.indexed());
		switch (kind) {
			case ENUM -> schema.put("enum", p.options());
			case REFERENCE -> schema.put("x-reference", p.referenceTypeId());
			case DATE -> schema.put("format", "date");
			case DECIMAL -> {
				schema.put("multipleOf", BigDecimal.ONE.movePointLeft(p.scale()));
				schema.put("x-precision", p.precision());
				schema.put("x-scale", p.scale());
			}
			default -> {
			}
		}
		if (!p.defaultValue().isEmpty()) {
			String value = PropertyValues.normalize(p, p.defaultValue());
			// JS 的 Number 无法表示所有长整型与定点数，控件回填保留精确文本。
			if (kind == ObjectPropertyType.INTEGER || kind == ObjectPropertyType.DECIMAL)
				schema.put("x-default-text", value);
			schema.put("default", switch (kind) {
				case BOOLEAN -> Boolean.valueOf(value);
				case INTEGER, DECIMAL -> new BigDecimal(value);
				default -> value;
			});
		}
		return schema;
	}

}
