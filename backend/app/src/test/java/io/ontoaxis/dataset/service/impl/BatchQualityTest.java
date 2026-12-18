package io.ontoaxis.dataset.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataset.dto.DatasetFieldDTO;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证分批交付时完整读取范围的约束和停止条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class BatchQualityTest {

	private final List<DatasetFieldDTO> fields = List.of(new DatasetFieldDTO("id", "编号", "", "", true, true));

	@Test
	void checksAllRowsBeforeDeliveringABatch() {
		var deliveries = new ArrayList<Integer>();
		var quality = new BatchQuality(fields, 8, rows -> deliveries.add(rows.size()));
		quality.accept(List.of(List.of("a")));
		assertThatThrownBy(() -> quality.accept(List.of(List.of("b"), List.of("a"))))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("重复");
		assertThat(deliveries).containsExactly(1);
		assertThat(quality.count()).isOne();
	}

	@Test
	void rejectsValuesBeyondTheConfiguredBudgetAcrossBatches() {
		var quality = new BatchQuality(fields, 1, rows -> {
		});
		quality.accept(List.of(List.of("a")));
		assertThatThrownBy(() -> quality.accept(List.of(List.of("b")))).isInstanceOf(BusinessException.class)
			.hasMessageContaining("1 个值");
		assertThat(quality.count()).isOne();
	}

	@Test
	void rejectsInvalidOrCancelledBatches() {
		var quality = new BatchQuality(fields, 8, rows -> {
			throw new AssertionError("不应交付");
		});
		assertThatThrownBy(() -> quality.accept(List.of(Collections.singletonList(null)))).hasMessageContaining("缺失");
		assertThatThrownBy(() -> quality.accept(List.of(List.of("a", "b")))).hasMessageContaining("结构");
		try {
			Thread.currentThread().interrupt();
			assertThatThrownBy(() -> quality.accept(List.of(List.of("c")))).hasMessageContaining("取消");
		}
		finally {
			Thread.interrupted();
		}
		assertThat(quality.count()).isZero();
	}

}
