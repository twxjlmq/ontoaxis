package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 限定三跳关联类型与方向的查询。
 *
 * @param startId 起点对象标识
 * @param linkTypeIds 按行走顺序指定的三个关联类型
 * @param reverse 每一跳是否反向
 * @param page 页码，从一开始
 * @param pageSize 每页数量
 * @author 乌草坡
 * @since 0.1.0
 */
public record GraphQueryDTO(String startId, List<String> linkTypeIds, List<Boolean> reverse, int page, int pageSize) {
}
