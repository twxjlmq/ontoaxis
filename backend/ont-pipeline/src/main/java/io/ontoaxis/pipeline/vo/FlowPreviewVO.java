package io.ontoaxis.pipeline.vo;

import java.time.Instant;
import java.util.List;
import io.ontoaxis.pipeline.dto.FlowPreviewDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 结构分析与有界试跑结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "结构分析与有界试跑结果")
public record FlowPreviewVO(
		@Schema(description = "输出结构", requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull FlowFieldVO> fields,
		@Schema(description = "参数化查询", requiredMode = Schema.RequiredMode.REQUIRED) String sql,
		@Schema(description = "试跑行", requiredMode = Schema.RequiredMode.REQUIRED) List<List<String>> rows,
		@Schema(description = "样例是否截断", requiredMode = Schema.RequiredMode.REQUIRED) boolean truncated,
		@Schema(description = "分析或读取时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant readAt,
		@Schema(description = "质量提示", requiredMode = Schema.RequiredMode.REQUIRED) List<String> issues,
		@Schema(description = "可逐行对照时的输入结构",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull FlowFieldVO> beforeFields,
		@Schema(description = "同次读取的输入行", requiredMode = Schema.RequiredMode.REQUIRED) List<List<String>> beforeRows,
		@Schema(description = "样例命中条数", requiredMode = Schema.RequiredMode.REQUIRED) int hits) {
	/**
	 * @param row 服务结果
	 * @return 向当前用户展示的内容
	 */
	public static FlowPreviewVO fromDTO(FlowPreviewDTO row) {
		return new FlowPreviewVO(row.fields().stream().map(FlowFieldVO::fromDTO).toList(), row.sql(), row.rows(),
				row.truncated(), row.readAt(), row.issues(),
				row.beforeFields().stream().map(FlowFieldVO::fromDTO).toList(), row.beforeRows(), row.hits());
	}
}
