package io.ontoaxis.object.vo;

import jakarta.validation.constraints.PositiveOrZero;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 对象类型删除条件。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "对象类型删除条件")
public record ObjectTypeChangeVO(
		@PositiveOrZero @Schema(description = "并发版本", requiredMode = Schema.RequiredMode.REQUIRED) long version) {

	/** 拒绝未声明的版本条件字段，防止未知配置被静默忽略。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("版本条件含有不支持的字段");
	}

}
