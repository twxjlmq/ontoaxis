package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 限定一至三跳关联类型与方向的查询。
 *
 * @param startId 起点对象标识
 * @param linkTypeIds 按行走顺序指定的关联类型
 * @param reverse 每一跳是否反向
 * @param page 页码，从一开始
 * @param pageSize 每页数量
 * @param search 可见终点标题关键词，空串不限
 * @param targetId 精确终点对象标识，空串不限
 * @author 乌草坡
 * @since 0.1.0
 */
public record GraphQueryDTO(String startId, List<String> linkTypeIds, List<Boolean> reverse, int page, int pageSize,
		String search, String targetId) {

	/** 旧查询没有终点筛选条件。 */
	public GraphQueryDTO(String startId, List<String> linkTypeIds, List<Boolean> reverse, int page, int pageSize) {
		this(startId, linkTypeIds, reverse, page, pageSize, "", "");
	}

	/** 固定类型链和方向，避免图库查询与 PG 复核期间参数发生变化。 */
	public GraphQueryDTO {
		linkTypeIds = linkTypeIds == null ? List.of() : linkTypeIds.stream().toList();
		reverse = reverse == null ? List.of() : reverse.stream().toList();
		search = search == null ? "" : search;
		targetId = targetId == null ? "" : targetId;
	}
}
