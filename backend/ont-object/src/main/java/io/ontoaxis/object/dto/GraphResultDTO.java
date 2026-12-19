package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 终点去重后的路径查询页。
 *
 * @param plan 实际查询计划 POSTGRESQL 或 NEO4J
 * @param total 不同终点数量
 * @param paths 当前页每个终点的一条代表路径
 * @author 乌草坡
 * @since 0.1.0
 */
public record GraphResultDTO(String plan, long total, List<GraphPathDTO> paths) {
}
