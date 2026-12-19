package io.ontoaxis.object.service.impl;

import java.util.List;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;

/**
 * 在当前批次读取中累计整数游标。前一边界参与重读，只有整次同步成功才随实例提交。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class SyncCursor {

	private static final Set<String> TYPES = Set.of("BIGINT", "INTEGER", "SMALLINT", "TINYINT");

	private final int position;

	private final Long lowerBound;

	private Long maximum;

	/**
	 * @param columns 当前固定数据集的输出列
	 * @param field 游标列，全量为空串
	 * @param lowerBound 最近一次同范围成功提交的值，无进度为空串
	 */
	SyncCursor(List<DatasetColumnDTO> columns, String field, String lowerBound) {
		this.lowerBound = lowerBound.isEmpty() ? null : parseCursorValue(lowerBound);
		this.maximum = this.lowerBound;
		if (field.isEmpty()) {
			this.position = -1;
			return;
		}
		int found = -1;
		for (int index = 0; index < columns.size(); index++) {
			var column = columns.get(index);
			if (field.equals(column.name())) {
				if (found >= 0 || !TYPES.contains(column.type().toUpperCase(java.util.Locale.ROOT)))
					throw invalid();
				found = index;
			}
		}
		if (found < 0)
			throw invalid();
		this.position = found;
	}

	/**
	 * 在暂存前拒绝空值、非法值或越过指定下界的行。行顺序不影响本次提交进度。
	 * @param batch 按数据集输出顺序读取的行
	 */
	void accept(List<List<String>> batch) {
		if (this.position < 0)
			return;
		for (var row : batch) {
			if (row.size() <= this.position)
				throw invalid();
			long current = parseCursorValue(row.get(this.position));
			if (this.lowerBound != null && current < this.lowerBound)
				throw invalid();
			if (this.maximum == null || current > this.maximum)
				this.maximum = current;
		}
	}

	/**
	 * @return 整批成功后可提交的最大值
	 */
	String value() {
		return this.maximum == null ? "" : this.maximum.toString();
	}

	private static long parseCursorValue(String value) {
		try {
			return Long.parseLong(value);
		}
		catch (NumberFormatException ex) {
			throw invalid();
		}
	}

	private static BusinessException invalid() {
		return new BusinessException(422, "SYNC_CURSOR_INVALID", "请选择单调递增的整数游标列，并检查空值、类型及读取范围");
	}

}
