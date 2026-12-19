package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 浏览器可见定义与不同查询用途下允许的属性。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectExplorerSchemaDTO(ObjectTypeSummaryDTO summary, ObjectTypeDefinitionDTO definition,
		List<String> searchable, List<String> masked, boolean protectedType, List<String> operations,
		List<String> editable) {
}
