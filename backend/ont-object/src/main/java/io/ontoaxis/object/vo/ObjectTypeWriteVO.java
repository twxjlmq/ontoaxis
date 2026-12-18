package io.ontoaxis.object.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象类型保存和试跑请求。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象类型保存和试跑请求")
public record ObjectTypeWriteVO(
		@PositiveOrZero @Schema(description = "并发版本，新建时为零", requiredMode = Schema.RequiredMode.REQUIRED) long version,
		@NotNull @Valid @Schema(description = "对象类型定义",
				requiredMode = Schema.RequiredMode.REQUIRED) ObjectTypeDefinitionVO definition) {

	/** 拒绝未声明的对象类型请求字段，防止未知配置被静默忽略。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("对象类型请求含有不支持的字段");
	}

}
