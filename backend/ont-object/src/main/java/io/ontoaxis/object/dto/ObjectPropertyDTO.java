package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 对象属性定义及来源。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectPropertyDTO(String code, String name, String type, boolean required, List<String> options,
		String defaultValue, int precision, int scale, String unit, String description, String display, boolean indexed,
		String source, String field, String referenceTypeId) {
}
