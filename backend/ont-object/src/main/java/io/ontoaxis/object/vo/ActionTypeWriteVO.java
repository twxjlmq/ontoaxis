package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * 动作类型写入参数。
 *
 * @param version 期望版本，新建为零
 * @param definition 动作定义
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "动作类型写入参数")
public record ActionTypeWriteVO(
		@NotNull @PositiveOrZero @Schema(description = "期望版本，新建为零",
				requiredMode = Schema.RequiredMode.REQUIRED) Long version,
		@NotNull @Valid @Schema(description = "动作定义",
				requiredMode = Schema.RequiredMode.REQUIRED) ActionDefinitionVO definition) {

	/**
	 * 拒绝客户端附加归属或未声明的字段。
	 * @param key 未知字段
	 * @param value 未知字段值
	 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("动作请求包含未声明的字段");
	}
}
