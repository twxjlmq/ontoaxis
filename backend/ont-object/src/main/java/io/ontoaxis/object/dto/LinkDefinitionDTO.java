package io.ontoaxis.object.dto;

import java.util.Map;

/**
 * 双向关联及端点映射。
 *
 * @param code 关联 API 名称
 * @param forwardName 从来源到目标的名称
 * @param reverseName 从目标到来源的名称
 * @param description 关联说明
 * @param sourceTypeId 来源对象类型
 * @param targetTypeId 目标对象类型
 * @param mode FOREIGN_KEY 或 DATASET
 * @param cardinality 端点基数
 * @param sourceField 来源属性或关联数据集列
 * @param targetField 目标属性或关联数据集列
 * @param datasetId 关联数据集标识，外键模式为空串
 * @param revision 数据集定义版本，外键模式为零
 * @param attributes 关联属性编码到外键端属性或数据集列的映射
 * @author 乌草坡
 * @since 0.1.0
 */
public record LinkDefinitionDTO(String code, String forwardName, String reverseName, String description,
		String sourceTypeId, String targetTypeId, String mode, String cardinality, String sourceField,
		String targetField, String datasetId, long revision, Map<String, String> attributes) {
}
