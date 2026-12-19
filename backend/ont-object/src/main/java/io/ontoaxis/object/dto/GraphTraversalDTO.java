package io.ontoaxis.object.dto;

import java.util.List;
import java.util.UUID;

/**
 * 已通过元模型验证的定长遍历。
 *
 * @param start 起点标识
 * @param links 按跳序排列的关联类型
 * @param types 起点至终点的节点类型
 * @param reverse 逐跳方向
 * @param at 查询统一有效时点，单位微秒
 * @param checkpoint 读取前投影状态，可空
 * @author 乌草坡
 * @since 0.1.0
 */
public record GraphTraversalDTO(UUID start, List<UUID> links, List<String> types, List<Boolean> reverse, long at,
		GraphCheckpointDTO checkpoint) {
}
