package io.ontoaxis.core.event;

import io.ontoaxis.core.entity.OntoEntity;

/**
 * 实体持久化变更的公共订阅契约。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public sealed interface DataChangeEvent permits SaveEntityEvent, UpdateEntityEvent, DeleteEntityEvent {

	/**
	 * @return 本次写入或删除的实体，值可随持久化过程变化，仅供读取
	 */
	OntoEntity<?> entity();

	/**
	 * @return 持久化操作类型
	 */
	ChangeType changeType();

	/**
	 * 根据已知的持久化操作构造对应事件，适用于以原生 SQL 写入的业务仓储。
	 * @param entity 实际写入或删除的实体
	 * @param changeType 持久化操作
	 * @return 对应操作的事件
	 */
	static DataChangeEvent of(OntoEntity<?> entity, ChangeType changeType) {
		return switch (changeType) {
			case CREATE -> new SaveEntityEvent(entity);
			case UPDATE -> new UpdateEntityEvent(entity);
			case DELETE -> new DeleteEntityEvent(entity);
		};
	}

	/**
	 * 持久化变更类型。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	enum ChangeType {

		CREATE, UPDATE, DELETE

	}

}
