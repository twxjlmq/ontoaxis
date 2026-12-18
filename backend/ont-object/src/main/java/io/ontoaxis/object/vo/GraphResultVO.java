package io.ontoaxis.object.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import io.ontoaxis.object.dto.GraphResultDTO;

/**
 * 终点去重后的三跳查询页。
 *
 * @param plan 实际查询计划 POSTGRESQL 或 NEO4J
 * @param total 不同终点数量
 * @param paths 当前页每个终点的一条代表路径
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "终点去重后的三跳查询页")
public record GraphResultVO(
		@Schema(description = "实际查询计划 POSTGRESQL 或 NEO4J", requiredMode = Schema.RequiredMode.REQUIRED) String plan,
		@Schema(description = "不同终点数量", requiredMode = Schema.RequiredMode.REQUIRED) long total,
		@Schema(description = "当前页每个终点的一条代表路径", requiredMode = Schema.RequiredMode.REQUIRED) List<GraphPathVO> paths) {
	/**
	 * @param value 已授权的业务结果
	 * @return 对外展示信息
	 */
	public static GraphResultVO from(GraphResultDTO value) {
		return new GraphResultVO(value.plan(), value.total(), value.paths().stream().map(GraphPathVO::from).toList());
	}
}
