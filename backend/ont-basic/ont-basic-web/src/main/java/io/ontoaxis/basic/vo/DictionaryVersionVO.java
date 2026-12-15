package io.ontoaxis.basic.vo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 发布或删除时确认用户看到的字典版本。
 *
 * @param version 预期版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "发布或删除时确认的字典版本")
public record DictionaryVersionVO(@Schema(description = "预期版本",
		requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @PositiveOrZero Integer version) {

}
