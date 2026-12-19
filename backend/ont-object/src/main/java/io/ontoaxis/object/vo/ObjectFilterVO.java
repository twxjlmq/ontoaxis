package io.ontoaxis.object.vo;

import java.util.List;

import io.ontoaxis.object.dto.ObjectFilterDTO;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 单个对象属性筛选条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "单个对象属性筛选条件")
public record ObjectFilterVO(
		@NotBlank @Size(max = 64) @Schema(description = "属性 API 名称",
				requiredMode = Schema.RequiredMode.REQUIRED) String property,
		@NotBlank @Size(max = 12) @Schema(description = "比较方式 EQ、NE、CONTAINS、GT、LT、GTE、LTE、EMPTY 或 IN",
				requiredMode = Schema.RequiredMode.REQUIRED) String operator,
		@NotNull @Size(max = 256) @Schema(description = "比较值，EMPTY 和 IN 时传空串",
				requiredMode = Schema.RequiredMode.REQUIRED) String value,
		@Size(min = 1, max = 100) @Schema(description = "IN 使用的字符串候选值，其他比较方式省略",
				requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<@NotBlank @Size(max = 256) String> values) {

	/**
	 * 转为待校验的属性条件。
	 * @return 查询服务接收的条件
	 */
	public ObjectFilterDTO toDTO() {
		return new ObjectFilterDTO(property, operator, value, values);
	}

}
