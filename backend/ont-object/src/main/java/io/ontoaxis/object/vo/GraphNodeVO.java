package io.ontoaxis.object.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.object.dto.GraphNodeDTO;

/**
 * 经 PG 核验的路径节点。
 *
 * @param id 对象标识
 * @param typeId 对象类型标识
 * @param title 当前可见标题
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "经 PG 核验的路径节点")
public record GraphNodeVO(@Schema(description = "对象标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "对象类型标识", requiredMode = Schema.RequiredMode.REQUIRED) String typeId,
		@Schema(description = "当前可见标题", requiredMode = Schema.RequiredMode.REQUIRED) String title) {
	/**
	 * @param value 已授权的业务结果
	 * @return 对外展示信息
	 */
	public static GraphNodeVO from(GraphNodeDTO value) {
		return new GraphNodeVO(value.id(), value.typeId(), value.title());
	}
}
