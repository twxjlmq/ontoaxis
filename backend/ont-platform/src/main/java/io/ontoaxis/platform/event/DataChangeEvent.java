package io.ontoaxis.platform.event;

import io.ontoaxis.platform.dto.DataChangeMetadataDTO;

/**
 * 描述一次数据变更，载荷使用已采集的不可变快照，不在消费时重查当前业务状态。
 *
 * @param before 变更前快照，新增时为空
 * @param after 变更后快照，删除时为空
 * @param metadata 可信来源和操作事实
 * @author 乌草坡
 * @since 0.1.0
 */
public record DataChangeEvent(Object before, Object after, DataChangeMetadataDTO metadata) {
}
