package io.ontoaxis.object.vo;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.GraphViewDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 个人分析视图，不保存业务数据。
 *
 * @param id 视图标识
 * @param name 视图名称
 * @param query 当前仍获授权的查询条件，失效时为空
 * @param table 是否展示为表格
 * @param audit 创建记录
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "个人图分析视图")
public record GraphViewVO(@Schema(description = "视图标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "视图名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(description = "已授权的关系查询条件，失效时为 null，仅可删除视图", nullable = true,
				requiredMode = Schema.RequiredMode.REQUIRED) GraphQueryVO query,
		@Schema(description = "是否展示为表格", requiredMode = Schema.RequiredMode.REQUIRED) boolean table,
		@Schema(description = "创建记录", requiredMode = Schema.RequiredMode.REQUIRED) RecordAuditDTO audit) {

	/**
	 * @param item 已核对的视图配置
	 * @return 接口视图
	 */
	public static GraphViewVO from(GraphViewDTO item) {
		var query = item.query();
		var conditions = query == null ? null : new GraphQueryVO(query.startId(), query.linkTypeIds(), query.reverse(),
				query.page(), query.pageSize(), query.search(), query.targetId());
		return new GraphViewVO(item.id(), item.name(), conditions, item.table(), item.audit());
	}
}
