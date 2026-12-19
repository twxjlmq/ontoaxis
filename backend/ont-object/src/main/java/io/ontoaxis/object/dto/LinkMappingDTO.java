package io.ontoaxis.object.dto;

import java.util.List;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;

/**
 * 本次匹配使用的业务键与有序数据集列。
 *
 * @param sourceKey 来源主键定义
 * @param targetKey 目标主键定义
 * @param columns 有序数据集列及类型，外键模式为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record LinkMappingDTO(ObjectPropertyDTO sourceKey, ObjectPropertyDTO targetKey, List<DatasetColumnDTO> columns) {
}
