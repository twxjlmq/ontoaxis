package io.ontoaxis.pipeline.vo;

import java.util.List;
import io.ontoaxis.pipeline.dto.FlowStepDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 转换路径中的单个操作。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "转换路径中的单个操作。")
public record FlowStepVO(
		@NotBlank @Size(max = 32) @Schema(description = "变换种类",
				requiredMode = Schema.RequiredMode.REQUIRED) String kind,
		@Size(max = 128) @Schema(description = "输出列或固定透视值") String target,
		@Valid @Schema(description = "列计算或条件") FlowExpressionVO expression,
		@Size(max = 50) @Schema(description = "列选择或分区键") List<@NotNull @Size(max = 128) String> fields,
		@Size(max = 32) @Schema(description = "聚合或窗口函数") String operator,
		@Size(max = 128) @Schema(description = "输入列或复用路径的节点标识") String field) {
	/**
	 * @return 供规则图保存和编译的配置
	 */
	public FlowStepDTO toDTO() {
		return new FlowStepDTO(kind, target, expression == null ? null : expression.toDTO(), fields, operator, field);
	}

	/**
	 * @param row 固定版本或草稿中的配置
	 * @return 编辑器可还原的配置
	 */
	public static FlowStepVO fromDTO(FlowStepDTO row) {
		return new FlowStepVO(row.kind(), row.target(),
				row.expression() == null ? null : FlowExpressionVO.fromDTO(row.expression()), row.fields(),
				row.operator(), row.field());
	}
}
