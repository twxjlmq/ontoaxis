package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 对象类型详情与版本记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectTypeDetailDTO(ObjectTypeSummaryDTO summary, long release, ObjectTypeDefinitionDTO definition,
		List<ObjectTypeVersionDTO> versions, List<String> references) {
}
