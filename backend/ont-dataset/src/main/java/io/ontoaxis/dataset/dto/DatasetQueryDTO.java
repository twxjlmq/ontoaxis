package io.ontoaxis.dataset.dto;

/**
 * 按指定版本读取。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatasetQueryDTO(long revision, String field, String value, int limit, String requestId, String retryOf,
		boolean exclude, String sortField, String sortDirection, boolean incremental, boolean preview) {
	/** 兼容既有查询，原有分批请求默认用于正式读取。 */
	public DatasetQueryDTO(long revision, String field, String value, int limit, String requestId, String retryOf,
			boolean exclude, String sortField, String sortDirection, boolean incremental) {
		this(revision, field, value, limit, requestId, retryOf, exclude, sortField, sortDirection, incremental, false);
	}

	/**
	 * 同步预览与正式执行使用相同范围，预览不进入数据集质量历史。
	 * @param revision 固定发布版本
	 * @param cursorField 增量游标字段，全量时为空串
	 * @param lowerBound 已提交的游标下界，无进度时为空串
	 * @param limit 本次读取行数限制
	 * @param requestId 单次读取标识
	 * @param preview 是否仅预览同步差异
	 * @return 同步批次读取请求
	 */
	public static DatasetQueryDTO sync(long revision, String cursorField, String lowerBound, int limit,
			String requestId, boolean preview) {
		return new DatasetQueryDTO(revision, cursorField, lowerBound, limit, requestId, "", false, "", "",
				!cursorField.isEmpty(), preview);
	}

	/** 交互检索沿用等值和排除语义。 */
	public DatasetQueryDTO(long revision, String field, String value, int limit, String requestId, String retryOf,
			boolean exclude, String sortField, String sortDirection) {
		this(revision, field, value, limit, requestId, retryOf, exclude, sortField, sortDirection, false);
	}

	/**
	 * @param revision 固定发布版本
	 * @param field 单调递增的游标列
	 * @param lowerBound 上次提交的整数下界，初次为空
	 * @param limit 本次读取行数限制
	 * @param requestId 单次读取标识
	 * @return 仅同步服务可发起的含下界分批读取
	 */
	public static DatasetQueryDTO incremental(long revision, String field, String lowerBound, int limit,
			String requestId) {
		return new DatasetQueryDTO(revision, field, lowerBound, limit, requestId, "", false, "", "", true);
	}

	/** 未指定列操作时保持等值查询，不对原有同步范围额外排序。 */
	public DatasetQueryDTO(long revision, String field, String value, int limit, String requestId, String retryOf) {
		this(revision, field, value, limit, requestId, retryOf, false, "", "");
	}
}
