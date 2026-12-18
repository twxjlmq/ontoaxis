package io.ontoaxis.dataconnection.entity;

/**
 * GET 接口的分页位置推进方式。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum ApiEndpointPageMode {

	/** 按页号逐页前进。 */
	PAGE,
	/** 按已返回的记录数推进偏移量。 */
	OFFSET,
	/** 将上一页的游标作为下一页位置。 */
	CURSOR

}
