package io.ontoaxis.pipeline.vo;

import java.util.List;
import io.ontoaxis.pipeline.dto.FlowExpressionDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 列、常量或带有序参数的函数。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "列、常量或带有序参数的函数。")
public record FlowExpressionVO(
		@NotBlank @Size(max = 32) @Schema(description = "运算名", requiredMode = Schema.RequiredMode.REQUIRED) String op,
		@Size(max = 256) @Schema(description = "列名、参数名、复用来源或常量") String value,
		@Valid @Size(max = 8) @Schema(description = "函数参数") List<@NotNull FlowExpressionVO> args) {
	/**
	 * @return 供规则图保存和编译的配置
	 */
	public FlowExpressionDTO toDTO() {
		return new FlowExpressionDTO(op, value,
				args == null ? null : args.stream().map(FlowExpressionVO::toDTO).toList());
	}

	/**
	 * @param row 固定版本或草稿中的配置
	 * @return 编辑器可还原的配置
	 */
	public static FlowExpressionVO fromDTO(FlowExpressionDTO row) {
		return new FlowExpressionVO(row.op(), row.value(),
				row.args() == null ? null : row.args().stream().map(FlowExpressionVO::fromDTO).toList());
	}
}
