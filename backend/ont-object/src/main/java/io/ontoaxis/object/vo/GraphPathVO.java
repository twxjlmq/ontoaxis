package io.ontoaxis.object.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.object.dto.GraphPathDTO;

/**
 * 按行走顺序返回的一至三个关联及沿途对象。
 *
 * @param nodes 授权对象
 * @param edgeIds 关联实例标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "按行走顺序返回的一至三个关联及沿途对象")
public record GraphPathVO(
		@Schema(description = "授权对象", requiredMode = Schema.RequiredMode.REQUIRED) List<GraphNodeVO> nodes,
		@Schema(description = "关联实例标识", requiredMode = Schema.RequiredMode.REQUIRED) List<String> edgeIds) {
	/**
	 * @param value 已授权的业务结果
	 * @return 对外展示信息
	 */
	public static GraphPathVO from(GraphPathDTO value) {
		return new GraphPathVO(value.nodes().stream().map(GraphNodeVO::from).toList(), value.edgeIds());
	}
}
