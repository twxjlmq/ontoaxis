package io.ontoaxis.core.event;

import io.ontoaxis.core.entity.OntoEntity;

/**
 * 实体更新事件。
 *
 * @param entity 已写入或删除的实体，供监听器只读使用
 * @author 乌草坡
 * @since 0.4.0
 */
public record UpdateEntityEvent(OntoEntity<?> entity) implements DataChangeEvent {

	@Override
	public ChangeType changeType() {
		return ChangeType.UPDATE;
	}

}
