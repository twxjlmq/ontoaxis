package io.ontoaxis.platform.vo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 为下拉框等选择组件提供通用选项，可用于枚举、字典和业务候选数据。
 *
 * @param <T> 选项值类型，不限定为枚举
 * @param value 稳定选项值
 * @param label 显示名称
 * @param description 选项说明
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "通用选择组件选项及说明")
public record ValueLabelDescriptionVO<T>(
		@Schema(description = "选项值", requiredMode = Schema.RequiredMode.REQUIRED) T value,
		@Schema(description = "显示名称", requiredMode = Schema.RequiredMode.REQUIRED) String label,
		@Schema(description = "选项说明", requiredMode = Schema.RequiredMode.REQUIRED) String description) {
}
