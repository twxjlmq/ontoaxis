package io.ontoaxis.object.service.impl;

import java.util.List;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 批次边界、乱序和缺失列。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class SyncCursorTest {

	private final List<DatasetColumnDTO> columns = List.of(new DatasetColumnDTO("seq", "bigint", ""));

	/** 从数据库上次确认值开始，同值和乱序批次均保留最大值。 */
	@Test
	void retainsMaximum() {
		var cursor = new SyncCursor(columns, "seq", "2");
		assertThat(cursor.value()).isEqualTo("2");
		cursor.accept(List.of(List.of("9"), List.of("2")));
		cursor.accept(List.of(List.of("5")));
		assertThat(cursor.value()).isEqualTo("9");
	}

	/** 回退、过界与无效游标不参与提交。 */
	@Test
	void rejectsDrift() {
		var cursor = new SyncCursor(columns, "seq", "2");
		for (String value : List.of("1", "1.5", "", "9223372036854775808"))
			assertThatThrownBy(() -> cursor.accept(List.of(List.of(value)))).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> new SyncCursor(columns, "absent", "")).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> new SyncCursor(List.of(new DatasetColumnDTO("seq", "varchar", "")), "seq", ""))
			.isInstanceOf(BusinessException.class);
	}

}
