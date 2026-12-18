package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 对象属性、映射来源和最近一百次变更。
 *
 * @param instance 当前对象
 * @param definition 写入时的来源映射，按当前属性范围裁剪
 * @param datasetId 固定的数据集标识
 * @param revision 数据集定义版本
 * @param readId 数据集读取标识
 * @param events 按版本倒序的变更
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectDetailDTO(ObjectInstanceDTO instance, ObjectTypeDefinitionDTO definition, String datasetId,
		long revision, String readId, List<ObjectEventDTO> events) {
}
