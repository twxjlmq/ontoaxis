package io.ontoaxis.dataset.dto;

/**
 * 按指定版本读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetQueryDTO(long revision, String field, String value, int limit, String requestId, String retryOf,
		boolean exclude, String sortField, String sortDirection) {
	/** 未指定列操作时保持等值查询，不对原有同步范围额外排序。 */
	public DatasetQueryDTO(long revision, String field, String value, int limit, String requestId, String retryOf) {
		this(revision, field, value, limit, requestId, retryOf, false, "", "");
	}
}
