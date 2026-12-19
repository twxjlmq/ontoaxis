package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 按行走顺序返回的一至三个关联及沿途对象。
 *
 * @param nodes 授权对象
 * @param edgeIds 关联实例标识
 * @author 乌草坡
 * @since 0.1.0
 */
public record GraphPathDTO(List<GraphNodeDTO> nodes, List<String> edgeIds) {
}
