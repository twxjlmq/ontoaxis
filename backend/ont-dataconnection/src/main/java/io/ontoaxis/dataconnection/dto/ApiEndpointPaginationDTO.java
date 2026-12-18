package io.ontoaxis.dataconnection.dto;

import io.ontoaxis.dataconnection.entity.ApiEndpointPageMode;

/**
 * GET 接口的自动分页规则。
 *
 * @param mode 分页方式
 * @param positionParam 页号、偏移量或游标的查询参数名
 * @param sizeParam 每页条数的查询参数名
 * @param start 起始页号或偏移量，游标模式为零
 * @param pageSize 每页条数，范围 1 到 1000
 * @param maxPages 最大请求页数，范围 1 到 100，含终止空页
 * @param nextCursorPath 下一游标的 JSON Pointer，仅游标模式必填，其他模式用空串
 * @param hasMorePath 是否有下一页的布尔值 JSON Pointer，留空按空页或游标结束
 * @author 乌草坡
 * @since 0.1.0
 */
public record ApiEndpointPaginationDTO(ApiEndpointPageMode mode, String positionParam, String sizeParam, int start,
		int pageSize, int maxPages, String nextCursorPath, String hasMorePath) {
}
