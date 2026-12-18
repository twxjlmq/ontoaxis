package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 对象类型工作定义及固定版本映射。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectTypeDefinitionDTO(String code, String name, String description, String titleProperty,
		List<String> identity, String datasetId, long revision, List<ObjectPropertyDTO> properties, String status,
		String visibility, String pluralName, String icon, String color, String deprecationReason,
		String deprecationDate, String replacementId) {
}
