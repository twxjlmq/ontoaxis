package io.ontoaxis.object.vo;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

import io.ontoaxis.core.validation.EnumValue;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 已授权对象类型中一个集合的定义。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象集合运算步骤")
public record ObjectSetStepVO(
		@NotNull @EnumValue(enumClass = ObjectSetOperator.class) @Schema(implementation = ObjectSetOperator.class,
				description = "MATCH 建立基础集合，其他算子依次组合左、右集合",
				requiredMode = Schema.RequiredMode.REQUIRED) String operator,
		@NotNull @Size(max = 128) @Schema(description = "当前集合关键字",
				requiredMode = Schema.RequiredMode.REQUIRED) String search,
		@NotNull @Size(max = 10) @Schema(description = "当前集合的筛选条件",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotNull @Valid ObjectFilterVO> filters,
		@Size(max = 200) @Schema(description = "选择的实例标识，省略时不限制，空数组表示空集合",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<@NotNull @Size(max = 36) String> ids) {
	/**
	 * @return 交给对象服务校验的筛选步骤
	 */
	public ObjectSetStepDTO toDTO() {
		return new ObjectSetStepDTO(ObjectSetOperator.valueOf(operator), search,
				filters.stream().map(ObjectFilterVO::toDTO).toList(), ids);
	}
}
