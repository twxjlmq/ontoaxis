package io.ontoaxis.object.vo;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对同类型对象按可见属性分组，忽略展示页码。
 *
 * @param query 集合范围
 * @param dimensions 分组属性
 * @param operator 统计方法
 * @param measure 数值属性
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象集合分组统计条件")
public record ObjectAggregateVO(
		@NotNull @Valid @Schema(description = "集合范围，统计不受分页限制",
				requiredMode = Schema.RequiredMode.REQUIRED) ObjectQueryVO query,
		@NotNull @Size(min = 1, max = 2) @Schema(description = "行和可选列的属性编码",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 128) String> dimensions,
		@NotNull @EnumValue(enumClass = ObjectAggregateOperator.class) @Schema(description = "聚合方法",
				implementation = ObjectAggregateOperator.class,
				requiredMode = Schema.RequiredMode.REQUIRED) String operator,
		@NotNull @Size(max = 128) @Schema(description = "聚合数值属性，计数时留空",
				requiredMode = Schema.RequiredMode.REQUIRED) String measure) {
}
