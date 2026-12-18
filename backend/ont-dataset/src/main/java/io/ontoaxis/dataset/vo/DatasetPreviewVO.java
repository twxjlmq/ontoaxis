package io.ontoaxis.dataset.vo;

import java.time.Instant;
import java.util.List;

import io.ontoaxis.dataset.dto.DatasetPreviewDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 本次有界读取结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "本次有界读取结果")
public record DatasetPreviewVO(@Schema(description = "读取标识", requiredMode = Schema.RequiredMode.REQUIRED) String id,
		@Schema(description = "读取开始时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant startedAt,
		@Schema(description = "本次读取的行", requiredMode = Schema.RequiredMode.REQUIRED) List<List<String>> rows,
		@Schema(description = "是否截断", requiredMode = Schema.RequiredMode.REQUIRED) boolean truncated,
		@Schema(description = "每列空值数", requiredMode = Schema.RequiredMode.REQUIRED) List<Integer> nullCounts,
		@Schema(description = "每列非空去重计数", requiredMode = Schema.RequiredMode.REQUIRED) List<Integer> distinctCounts,
		@Schema(description = "质量报告", requiredMode = Schema.RequiredMode.REQUIRED) List<String> issues) {
	/** 仅返回展示所需的字段。 */
	public static DatasetPreviewVO from(DatasetPreviewDTO item) {
		return new DatasetPreviewVO(item.id(), item.startedAt(), item.rows(), item.truncated(), item.nullCounts(),
				item.distinctCounts(), item.issues());
	}
}
